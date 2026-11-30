package com.agentlab.investigator.workspace;

import com.agentlab.investigator.workspace.models.CodeLine;
import com.agentlab.investigator.workspace.models.CodeSearchResponse;
import com.agentlab.investigator.workspace.models.CodeSearchResult;
import com.agentlab.investigator.workspace.models.CodeSnippetResponse;
import com.agentlab.investigator.workspace.models.DirectoryFileCount;
import com.agentlab.investigator.workspace.models.FileHitCount;
import com.agentlab.investigator.workspace.models.MatchMode;
import com.agentlab.investigator.workspace.models.MatchType;
import com.agentlab.investigator.workspace.models.SearchCompleteness;
import com.agentlab.investigator.workspace.models.WorkspaceFileScanResult;
import io.micrometer.common.util.StringUtils;
import org.springframework.stereotype.Service;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

@Service
public class WorkspaceService {
    private final WorkspaceProperties workspaceProperties;

    public WorkspaceService(WorkspaceProperties workspaceProperties) {
        this.workspaceProperties = workspaceProperties;
    }
    private static final int MAX_KEYWORD_LENGTH = 200;
    private static final long MAX_FILE_SIZE = 1024 * 1024;
    private static final int MAX_PAGE_SIZE = 100;
    private static final int DEFAULT_SNIPPET_LINES = 50;
    private static final int MAX_SNIPPET_LINES = 200;
    private static final long SEARCH_CACHE_TTL_MILLIS = 120_000;
    private static final int SEARCH_CACHE_SIZE = 8;

    /** 同一次搜索的全量命中。翻页只切这份结果，不再读文件。 */
    private final Map<String, SearchSnapshot> searchCache = new LinkedHashMap<>();

    private static final int SEARCH_FLAGS =
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE;

    private static final Pattern COMMENT_LINE = Pattern.compile(
            "^(//|/\\*|\\*|<!--|--\\s|#)"
    );
    private static final Pattern IMPORT_LINE = Pattern.compile(
            "^(import|package|using)\\s|#include\\b|#import\\b"
    );
    private static final Pattern ANNOTATION_LINE = Pattern.compile(
            "^@\\w+"
    );
    private static final Pattern TYPE_DECLARATION_LINE = Pattern.compile(
            "^(?:(?:public|protected|private|abstract|final|static|sealed|non-sealed)\\s+)*"
                    + "(?:class|interface|enum|record|struct|trait)\\b"
    );
    private static final Pattern MODIFIER_LINE = Pattern.compile(
            "^(?:@\\w+(?:\\([^)]*\\))?\\s*)*"
                    + "(?:public|protected|private|static|final|abstract|synchronized|native|default"
                    + "|def|func|function|fn|fun)\\b"
    );
    private static final Pattern XML_OPEN_TAG_LINE = Pattern.compile(
            "^<[A-Za-z][\\w:.-]*\\b"
    );
    private static final Pattern SQL_DDL_LINE = Pattern.compile(
            "^(?:create|alter)\\s+(?:(?:or\\s+replace)\\s+)?(?:unique\\s+)?"
                    + "(?:table|index|view|procedure|function|trigger|schema|database)\\b",
            Pattern.CASE_INSENSITIVE
    );

    private record SearchPatterns(
            Pattern line,
            Pattern keyDeclaration,
            String prefilter
    ) {}
    public boolean isValid() {
        String pathStr = workspaceProperties.getRootPath();
        if (StringUtils.isBlank(pathStr)) {
            return false;
        }
        Path path = Path.of(pathStr);
        if (!Files.exists(path) || !Files.isDirectory(path)) {
            return false;
        }
        return true;
    }
    public Path resolvePath(String relativePath) {

        if (StringUtils.isBlank(relativePath)
                || StringUtils.isBlank(workspaceProperties.getRootPath())) {
            throw new IllegalArgumentException("Path cannot be blank");
        }

        Path root = Path.of(workspaceProperties.getRootPath())
                .toAbsolutePath()
                .normalize();

        Path input = Path.of(relativePath);

        if (input.isAbsolute()) {
            throw new IllegalArgumentException("Absolute path is not allowed");
        }

        Path candidate = root.resolve(input).normalize();

        if (!candidate.startsWith(root)) {
            throw new SecurityException("Path traversal detected");
        }

        return candidate;
    }
    public List<String> listProjectFiles(String relativePath) {

        Path root = Path.of(workspaceProperties.getRootPath())
                .toAbsolutePath()
                .normalize();

        Path target = resolvePath(relativePath);

        if (target == null || !Files.isDirectory(target)) {
            return List.of();
        }

        List<String> result = new ArrayList<>();
        int maxFiles = workspaceProperties.getMaxFiles();
        Set<String> excludedDirs = workspaceProperties.getExcludedDirs();

        try {
            Files.walkFileTree(target, new SimpleFileVisitor<>() {

                @Override
                public FileVisitResult preVisitDirectory(
                        Path dir, BasicFileAttributes attrs) {

                    // 排除不需要扫描的目录
                    if (!dir.equals(target)
                            && excludedDirs.contains(dir.getFileName().toString())) {
                        return FileVisitResult.SKIP_SUBTREE;
                    }

                    return FileVisitResult.CONTINUE;
                }

                @Override
                public FileVisitResult visitFile(
                        Path file, BasicFileAttributes attrs) {

                    // 只收集普通文件，不收集符号链接
                    if (attrs.isRegularFile() && !attrs.isSymbolicLink()) {

                        result.add(root.relativize(file).toString()
                                .replace("\\", "/"));

                        if (result.size() >= maxFiles) {
                            return FileVisitResult.TERMINATE;
                        }
                    }

                    return FileVisitResult.CONTINUE;
                }
            });

            return result;

        } catch (IOException e) {
            throw new IllegalStateException(
                    "Failed to list workspace files", e);
        }
    }
    /**
     * 解析路径并做安全检查，通过后返回真实文件。
     * 搜索和按行读取都从这里进，避免大文件在读内容之前就被整文件拒绝。
     */
    private Path openWorkspaceFile(String relativePath) {
        Path filePath = resolvePath(relativePath);

        try {
            Path rootReal = Path.of(workspaceProperties.getRootPath()).toRealPath();
            Path realFile = filePath.toRealPath();

            if (!realFile.startsWith(rootReal)) {
                throw new SecurityException("File is outside workspace");
            }

            Path relativeRealPath = rootReal.relativize(realFile);
            if (isSensitiveFile(relativeRealPath)) {
                throw new SecurityException("Sensitive file access denied");
            }

            if (!Files.isRegularFile(realFile)) {
                throw new IllegalArgumentException("Not a regular file");
            }
            if (!isAllowedFile(realFile)) {
                throw new SecurityException("File extension not allowed");
            }
            return realFile;
        } catch (IOException e) {
            throw new IllegalStateException("Failed to access file", e);
        }
    }

    public String readFile(String relativePath) {
        Path realFile = openWorkspaceFile(relativePath);

        try (InputStream inputStream = Files.newInputStream(realFile)) {
            // 整文件读取仍限制 1MB。搜索和 readCode 不走这里，而是按行读。
            byte[] content = inputStream.readNBytes((int) MAX_FILE_SIZE + 1);
            if (content.length > MAX_FILE_SIZE) {
                throw new SecurityException("File size exceeds limit");
            }
            return new String(content, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException("Failed to access file", e);
        }
    }
    private boolean isAllowedFile(Path path) {
        String fileName = path.getFileName().toString();

        int index = fileName.lastIndexOf(".");

        if (index < 0) {
            return false;
        }

        String extension = fileName.substring(index).toLowerCase(Locale.ROOT);

        return workspaceProperties.getAllowedExtensions().contains(extension);
    }
    private boolean isSensitiveFile(Path relativePath) {
        Path current = relativePath;

        while (current != null) {
            String name = current.getFileName() == null
                    ? ""
                    : current.getFileName().toString().toLowerCase(Locale.ROOT);

            // 检查完整敏感文件名
            if (workspaceProperties.getSensitiveFiles()
                    .stream()
                    .anyMatch(s -> s.equalsIgnoreCase(name))) {
                return true;
            }

            // 检查 .env 文件
            if (name.equals(".env") || name.startsWith(".env.")) {
                return true;
            }

            // 检查敏感目录
            if (workspaceProperties.getSensitiveDirs()
                    .stream()
                    .anyMatch(s -> s.equalsIgnoreCase(name))) {
                return true;
            }

            current = current.getParent();
        }

        return false;
    }
    private static String normalizeKeyword(String keyword) {
        if (keyword == null) {
            throw new IllegalArgumentException(
                    "Search keyword cannot be blank"
            );
        }

        String normalized = keyword
                // NBSP 不会被 strip() 视为空白，先统一成普通空格
                .replace('\u00A0', ' ')
                // 去掉零宽空格与 BOM
                .replace("\u200B", "")
                .replace("\uFEFF", "")
                .strip();

        if (normalized.isEmpty()) {
            throw new IllegalArgumentException(
                    "Search keyword cannot be blank"
            );
        }

        if (normalized.length() > MAX_KEYWORD_LENGTH) {
            throw new IllegalArgumentException(
                    "Search keyword is too long, max "
                            + MAX_KEYWORD_LENGTH
            );
        }

        return normalized;
    }
    private boolean isSearchableFile(String relativePath) {
        Path path = Path.of(relativePath);
        String fileName = path.getFileName().toString();

        int index = fileName.lastIndexOf(".");

        if (index < 0) {
            return false;
        }

        String extension = fileName.substring(index)
                .toLowerCase(Locale.ROOT);

        if (!workspaceProperties.getAllowedExtensions().contains(extension)) {
            return false;
        }

        return !isSensitiveFile(path);
    }
    public CodeSearchResponse searchCode(
            String keyword,
            String relativePath,
            int page,
            int pageSize,
            MatchMode matchMode
    ) {
        String normalizedKeyword = normalizeKeyword(keyword);
        MatchMode mode = matchMode == null ? MatchMode.LITERAL : matchMode;

        if (page < 1) {
            throw new IllegalArgumentException(
                    "Page must be greater than 0"
            );
        }

        if (pageSize <= 0) {
            throw new IllegalArgumentException(
                    "Page size must be greater than 0"
            );
        }

        // 限制单页最大返回数量
        pageSize = Math.min(pageSize, MAX_PAGE_SIZE);
        int maxHitsPerFile = Math.max(1, workspaceProperties.getMaxHitsPerFile());

        String searchPath = StringUtils.isBlank(relativePath)
                ? "."
                : relativePath.replace('\\', '/');

        // 相同关键字、目录、匹配方式两分钟内复用全量结果，翻页不再把文件读一遍
        String cacheKey = workspaceProperties.getRootPath()
                + "\n" + normalizeSearchPath(searchPath)
                + "\n" + normalizedKeyword
                + "\n" + mode
                + "\n" + maxHitsPerFile
                + "\n" + workspaceProperties.getMaxFiles();

        SearchSnapshot snapshot = findCachedSearch(cacheKey);
        if (snapshot == null) {
            snapshot = searchInWorkspace(
                    normalizedKeyword, searchPath, mode, maxHitsPerFile
            );
            rememberSearch(cacheKey, snapshot);
        }

        int totalMatches = snapshot.results.size();
        int totalPages = (int) Math.ceil((double) totalMatches / pageSize);
        long offset = (long) (page - 1) * pageSize;
        int fromIndex = offset >= totalMatches ? totalMatches : (int) offset;
        int toIndex = Math.min(fromIndex + pageSize, totalMatches);

        return new CodeSearchResponse(
                snapshot.results.subList(fromIndex, toIndex),
                page,
                pageSize,
                totalMatches,
                totalPages,
                page < totalPages,
                snapshot.scannedFiles,
                snapshot.skippedFiles,
                snapshot.failedFiles,
                snapshot.scanTruncated,
                snapshot.discoveredFiles,
                snapshot.completeness,
                snapshot.fileHits.size(),
                snapshot.fileHits,
                snapshot.directories
        );
    }

    /**
     * 一次搜索的全过程：
     * 1. 列出目录下全部可搜索文件，不在这里按 200 截断。
     * 2. 文件数没超上限，或者全挤在同一个目录、没法再缩小：把这些文件的内容读完。
     * 3. 文件数超了，并且下面还有子目录：不读子目录内容，只返回每个子目录有多少文件。
     *    当前目录自己的文件如果不多，仍然读掉，因为它们没有更小的路径。
     * 4. 每个读到的文件先把命中分好类，再留下优先级最高的若干条。
     */
    private SearchSnapshot searchInWorkspace(
            String keyword,
            String searchPath,
            MatchMode mode,
            int maxHitsPerFile
    ) {
        SearchPatterns patterns = compilePatterns(keyword, mode);
        Matcher matcher = patterns.line().matcher("");
        int maxFiles = Math.max(1, workspaceProperties.getMaxFiles());
        String normalizedSearchPath = normalizeSearchPath(searchPath);

        List<String> searchable = new ArrayList<>();
        for (String file : scanProjectFiles(searchPath).files()) {
            if (isSearchableFile(file)) {
                searchable.add(file);
            }
        }
        searchable.sort(String::compareTo);

        // 按「搜索目录下的第一级」分组。customer/A.java 在搜索根目录时归到 customer。
        Map<String, List<String>> filesByDirectory = new TreeMap<>();
        for (String file : searchable) {
            String directory = directChildDirectory(normalizedSearchPath, file);
            filesByDirectory.computeIfAbsent(directory, key -> new ArrayList<>()).add(file);
        }

        boolean hasChildDirectory = false;
        for (String directory : filesByDirectory.keySet()) {
            if (!directory.equals(normalizedSearchPath)) {
                hasChildDirectory = true;
                break;
            }
        }

        List<String> filesToRead = new ArrayList<>();
        List<DirectoryFileCount> directories = new ArrayList<>();
        boolean scanTruncated = false;

        if (searchable.size() <= maxFiles || !hasChildDirectory) {
            filesToRead.addAll(searchable);
        } else {
            scanTruncated = true;
            List<String> filesHere = filesByDirectory.getOrDefault(
                    normalizedSearchPath, List.of()
            );
            if (filesHere.size() <= maxFiles) {
                filesToRead.addAll(filesHere);
            } else {
                directories.add(new DirectoryFileCount(
                        normalizedSearchPath, filesHere.size()
                ));
            }
            for (Map.Entry<String, List<String>> entry : filesByDirectory.entrySet()) {
                if (entry.getKey().equals(normalizedSearchPath)) {
                    continue;
                }
                directories.add(new DirectoryFileCount(
                        entry.getKey(), entry.getValue().size()
                ));
            }
        }

        List<CodeSearchResult> allResults = new ArrayList<>();
        List<FileHitCount> fileHits = new ArrayList<>();
        List<String> failedFiles = new ArrayList<>();
        boolean fileTruncated = false;
        int scannedFiles = 0;
        int skippedFiles = 0;

        for (String file : filesToRead) {
            Path realFile;
            try {
                realFile = openWorkspaceFile(file);
            } catch (SecurityException e) {
                skippedFiles++;
                continue;
            } catch (IllegalStateException | IllegalArgumentException e) {
                failedFiles.add(file);
                continue;
            }

            List<CodeSearchResult> hits = new ArrayList<>();
            try (BufferedReader reader = Files.newBufferedReader(
                    realFile, StandardCharsets.UTF_8)) {
                String line;
                int lineNumber = 0;
                while ((line = reader.readLine()) != null) {
                    lineNumber++;
                    if (patterns.prefilter() != null
                            && !line.toLowerCase(Locale.ROOT).contains(patterns.prefilter())) {
                        continue;
                    }
                    if (!matcher.reset(line).find()) {
                        continue;
                    }
                    String trimmed = line.trim();
                    hits.add(new CodeSearchResult(
                            file,
                            lineNumber,
                            trimmed,
                            leadingWhitespace(line),
                            classifyLine(trimmed, patterns)
                    ));
                }
            } catch (IOException e) {
                failedFiles.add(file);
                continue;
            }
            scannedFiles++;

            if (hits.isEmpty()) {
                continue;
            }

            // 先按声明、调用、import、注释排，再截断。避免文件前面的调用把后面的声明挤掉。
            hits.sort(Comparator
                    .comparingInt((CodeSearchResult hit) -> hit.matchType().getOrder())
                    .thenComparingInt(CodeSearchResult::lineNumber));

            int returned = Math.min(hits.size(), maxHitsPerFile);
            allResults.addAll(hits.subList(0, returned));
            fileHits.add(new FileHitCount(file, hits.size(), returned));
            if (returned < hits.size()) {
                fileTruncated = true;
            }
        }

        allResults.sort(Comparator
                .comparingInt((CodeSearchResult hit) -> hit.matchType().getOrder())
                .thenComparing(CodeSearchResult::filePath)
                .thenComparingInt(CodeSearchResult::lineNumber));
        fileHits.sort(Comparator
                .comparingInt(FileHitCount::totalHits).reversed()
                .thenComparing(FileHitCount::filePath));

        SearchCompleteness completeness;
        if (scanTruncated) {
            completeness = SearchCompleteness.TRUNCATED;
        } else if (skippedFiles > 0 || !failedFiles.isEmpty() || fileTruncated) {
            completeness = SearchCompleteness.PARTIAL;
        } else {
            completeness = SearchCompleteness.COMPLETE;
        }

        return new SearchSnapshot(
                System.currentTimeMillis(),
                allResults,
                fileHits,
                scannedFiles,
                skippedFiles,
                failedFiles,
                scanTruncated,
                searchable.size(),
                completeness,
                directories
        );
    }

    private SearchSnapshot findCachedSearch(String cacheKey) {
        synchronized (searchCache) {
            SearchSnapshot cached = searchCache.get(cacheKey);
            if (cached == null) {
                return null;
            }
            if (System.currentTimeMillis() - cached.createdAtMillis > SEARCH_CACHE_TTL_MILLIS) {
                searchCache.remove(cacheKey);
                return null;
            }
            return cached;
        }
    }

    private void rememberSearch(String cacheKey, SearchSnapshot snapshot) {
        synchronized (searchCache) {
            searchCache.remove(cacheKey);
            searchCache.put(cacheKey, snapshot);
            while (searchCache.size() > SEARCH_CACHE_SIZE) {
                String oldest = searchCache.keySet().iterator().next();
                searchCache.remove(oldest);
            }
        }
    }

    /** 把搜索路径规范成相对工作区根目录的形式，根目录用 "."。 */
    private String normalizeSearchPath(String searchPath) {
        Path root = Path.of(workspaceProperties.getRootPath())
                .toAbsolutePath()
                .normalize();
        Path target = resolvePath(searchPath);
        String relative = root.relativize(target).toString().replace('\\', '/');
        if (relative.isEmpty()) {
            return ".";
        }
        return relative;
    }

    /**
     * 文件属于搜索目录下的哪一个直接子目录。
     * 文件自己就在搜索目录里时，返回搜索目录。
     */
    private static String directChildDirectory(String searchPath, String filePath) {
        String base = ".".equals(searchPath) ? "" : searchPath + "/";
        String rest = filePath.startsWith(base)
                ? filePath.substring(base.length())
                : filePath;
        int slash = rest.indexOf('/');
        if (slash < 0) {
            return searchPath;
        }
        String childName = rest.substring(0, slash);
        if (base.isEmpty()) {
            return childName;
        }
        return base + childName;
    }

    private SearchPatterns compilePatterns(String keyword, MatchMode mode) {
        if (mode == MatchMode.REGEX) {
            try {
                return new SearchPatterns(
                        Pattern.compile(keyword, SEARCH_FLAGS), null, null
                );
            } catch (PatternSyntaxException e) {
                throw new IllegalArgumentException(
                        "Invalid regex pattern: " + e.getMessage(), e
                );
            }
        }

        // WHOLE_WORD 模式下关键字前后不能紧跟标识符字符
        String atom = mode == MatchMode.WHOLE_WORD
                ? "(?<![\\w$])" + Pattern.quote(keyword) + "(?![\\w$])"
                : Pattern.quote(keyword);

        return new SearchPatterns(
                Pattern.compile(atom, SEARCH_FLAGS),
                // yaml / properties 里以关键字作为 key 的行视为声明
                Pattern.compile("^" + atom + "\\s*[:=]", SEARCH_FLAGS),
                keyword.toLowerCase(Locale.ROOT)
        );
    }

    private MatchType classifyLine(String trimmed, SearchPatterns patterns) {
        if (IMPORT_LINE.matcher(trimmed).find()) {
            return MatchType.IMPORT;
        }
        if (COMMENT_LINE.matcher(trimmed).find()) {
            return MatchType.COMMENT;
        }
        if (ANNOTATION_LINE.matcher(trimmed).find()
                || TYPE_DECLARATION_LINE.matcher(trimmed).find()
                || MODIFIER_LINE.matcher(trimmed).find()
                || XML_OPEN_TAG_LINE.matcher(trimmed).find()
                || SQL_DDL_LINE.matcher(trimmed).find()
                || (patterns.keyDeclaration() != null
                        && patterns.keyDeclaration().matcher(trimmed).find())) {
            return MatchType.DECLARATION;
        }
        return MatchType.USAGE;
    }

    private static int leadingWhitespace(String line) {
        int width = 0;
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (c == '\t') {
                width += 4;
            } else if (c == ' ') {
                width++;
            } else {
                break;
            }
        }
        return width;
    }
    public CodeSnippetResponse readCodeLines(
            String relativePath,
            Integer startLine,
            Integer lineCount
    ) {
        int start = startLine == null ? 1 : startLine;
        int count = lineCount == null ? DEFAULT_SNIPPET_LINES : lineCount;

        if (start < 1) {
            throw new IllegalArgumentException(
                    "Start line must be greater than 0"
            );
        }
        if (count < 1) {
            throw new IllegalArgumentException(
                    "Line count must be greater than 0"
            );
        }
        count = Math.min(count, MAX_SNIPPET_LINES);

        // 按行读，不把整个文件载入内存，超过 1MB 的文件也能读到后面的行
        Path realFile = openWorkspaceFile(relativePath);
        List<CodeLine> snippet = new ArrayList<>();
        int lineNumber = 0;
        try (BufferedReader reader = Files.newBufferedReader(
                realFile, StandardCharsets.UTF_8)) {
            String line;
            while ((line = reader.readLine()) != null) {
                lineNumber++;
                if (lineNumber >= start && snippet.size() < count) {
                    snippet.add(new CodeLine(lineNumber, line));
                }
            }
        } catch (IOException e) {
            throw new IllegalStateException("Failed to access file", e);
        }

        int totalLines = lineNumber;
        int fromIndex = start > totalLines ? totalLines : start - 1;
        int toIndex = Math.min(fromIndex + count, totalLines);

        return new CodeSnippetResponse(
                relativePath.replace('\\', '/'),
                fromIndex + 1,
                toIndex,
                totalLines,
                snippet,
                fromIndex > 0,
                toIndex < totalLines
        );
    }

    public WorkspaceFileScanResult scanProjectFiles(String relativePath) {

        Path root = Path.of(workspaceProperties.getRootPath())
                .toAbsolutePath()
                .normalize();

        Path target = resolvePath(relativePath);

        if (!Files.isDirectory(target)) {
            return new WorkspaceFileScanResult(
                    List.of(),
                    workspaceProperties.getMaxFiles(),
                    false
            );
        }

        List<String> result = new ArrayList<>();

        Set<String> excludedDirs = workspaceProperties.getExcludedDirs();

        try {
            Files.walkFileTree(target, new SimpleFileVisitor<>() {

                @Override
                public FileVisitResult preVisitDirectory(
                        Path dir,
                        BasicFileAttributes attrs) {

                    if (!dir.equals(target)
                            && excludedDirs.contains(
                            dir.getFileName().toString())) {
                        return FileVisitResult.SKIP_SUBTREE;
                    }

                    return FileVisitResult.CONTINUE;
                }

                @Override
                public FileVisitResult visitFile(
                        Path file,
                        BasicFileAttributes attrs) {

                    if (attrs.isRegularFile() && !attrs.isSymbolicLink()) {
                        result.add(root.relativize(file).toString()
                                .replace("\\", "/"));
                    }

                    return FileVisitResult.CONTINUE;
                }
            });

            result.sort(String::compareTo);

            // 这里只负责把文件列全。要不要读内容，由 searchInWorkspace 按 maxFiles 决定。
            return new WorkspaceFileScanResult(
                    result,
                    workspaceProperties.getMaxFiles(),
                    false
            );

        } catch (IOException e) {
            throw new IllegalStateException(
                    "Failed to scan workspace files", e);
        }
    }

    private record SearchSnapshot(
            long createdAtMillis,
            List<CodeSearchResult> results,
            List<FileHitCount> fileHits,
            int scannedFiles,
            int skippedFiles,
            List<String> failedFiles,
            boolean scanTruncated,
            int discoveredFiles,
            SearchCompleteness completeness,
            List<DirectoryFileCount> directories
    ) {
    }
}
