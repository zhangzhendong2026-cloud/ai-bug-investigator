package com.agentlab.investigator.workspace;

import com.agentlab.investigator.workspace.models.CodeLine;
import com.agentlab.investigator.workspace.models.CodeSearchResponse;
import com.agentlab.investigator.workspace.models.CodeSearchResult;
import com.agentlab.investigator.workspace.models.CodeSnippetResponse;
import com.agentlab.investigator.workspace.models.FileHitCount;
import com.agentlab.investigator.workspace.models.MatchMode;
import com.agentlab.investigator.workspace.models.MatchType;
import com.agentlab.investigator.workspace.models.SearchCompleteness;
import com.agentlab.investigator.workspace.models.WorkspaceFileScanResult;
import io.micrometer.common.util.StringUtils;
import org.springframework.stereotype.Service;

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
    public String readFile(String relativePath){
        Path filePath = resolvePath(relativePath);

        if (filePath == null) {
            throw new IllegalArgumentException("Invalid file path");
        }

        try {
            // 获取 Workspace 的真实路径
            Path rootReal = Path.of(workspaceProperties.getRootPath()).toRealPath();

            // 获取目标文件的真实路径，会解析符号链接
            Path realFile = filePath.toRealPath();

            // 确保真实文件仍然位于 Workspace 内
            if (!realFile.startsWith(rootReal)) {
                throw new SecurityException("File is outside workspace");
            }

            // 转换成 Workspace 内的相对路径
            Path relativeRealPath = rootReal.relativize(realFile);

            // 检查是否属于敏感文件或敏感目录
            if (isSensitiveFile(relativeRealPath)) {
                throw new SecurityException("Sensitive file access denied");
            }

            if (!Files.isRegularFile(realFile)) {
                throw new IllegalArgumentException("Not a regular file");
            }
            if(!isAllowedFile(realFile)) {
                throw new SecurityException("File extension not allowed");
            }
//            if (Files.size(realFile) > MAX_FILE_SIZE) {
//                throw new SecurityException("File size exceeds limit");
//            }
//            // 8. 使用 UTF-8 读取文件
//            return Files.readString(realFile, StandardCharsets.UTF_8);
            try (InputStream inputStream = Files.newInputStream(realFile)) {

                // 最多读取 1MB + 1 字节
                byte[] content = inputStream.readNBytes(
                        (int) MAX_FILE_SIZE + 1
                );

                // 如果读取到第 1MB + 1 个字节，说明超限
                if (content.length > MAX_FILE_SIZE) {
                    throw new SecurityException("File size exceeds limit");
                }

                // 将字节转换成 UTF-8 字符串
                return new String(content, StandardCharsets.UTF_8);
            }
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

        SearchPatterns patterns = compilePatterns(normalizedKeyword, mode);

        // 关键词在本次请求内只编译一次，所有文件的所有行复用同一个 Matcher
        Matcher matcher = patterns.line().matcher("");

        String searchPath = StringUtils.isBlank(relativePath)
                ? "."
                : relativePath;

//        List<String> files = listProjectFiles(searchPath);
        WorkspaceFileScanResult scanResult =
                scanProjectFiles(searchPath);

        List<String> files = new ArrayList<>(scanResult.files());
        // 文件路径排序，确保扫描顺序稳定
        files.sort(String::compareTo);

        List<CodeSearchResult> allResults = new ArrayList<>();
        List<FileHitCount> fileHits = new ArrayList<>();
        List<String> failedFiles = new ArrayList<>();

        boolean fileTruncated = false;
        int scannedFiles = 0;
        int skippedFiles = 0;

        for (String file : files) {
            // 白名单外的文件不参与搜索，也不计入 skippedFiles
            if (!isSearchableFile(file)) {
                continue;
            }

            try {
                String content = readFile(file);
                scannedFiles++;

                // 预筛：整个文件都不含关键字时，跳过切行和逐行匹配
                if (patterns.prefilter() != null
                        && !content.toLowerCase(Locale.ROOT)
                                .contains(patterns.prefilter())) {
                    continue;
                }

                String[] lines = content.split("\\R", -1);
                int hitsInFile = 0;
                int returnedInFile = 0;

                for (int i = 0; i < lines.length; i++) {
                    String line = lines[i];
                    if (!matcher.reset(line).find()) {
                        continue;
                    }

                    hitsInFile++;
                    if (returnedInFile >= maxHitsPerFile) {
                        continue;
                    }
                    returnedInFile++;

                    String trimmed = line.trim();
                    allResults.add(new CodeSearchResult(
                            file,
                            i + 1,
                            trimmed,
                            leadingWhitespace(line),
                            classifyLine(trimmed, patterns)
                    ));
                }

                if (hitsInFile > 0) {
                    fileHits.add(new FileHitCount(
                            file, hitsInFile, returnedInFile
                    ));
                    fileTruncated |= returnedInFile < hitsInFile;
                }

            } catch (SecurityException e) {
                skippedFiles++;
            } catch (IllegalStateException e) {
                failedFiles.add(file);
            }
        }

        // 先按命中类型（声明 > 调用 > import > 注释），再按文件路径、行号稳定排序
        allResults.sort(
                Comparator.comparingInt(
                                (CodeSearchResult r) -> r.matchType().getOrder())
                        .thenComparing(CodeSearchResult::filePath)
                        .thenComparingInt(CodeSearchResult::lineNumber)
        );
        // 命中最多的文件排前面，让 agent 一眼看出关键字的分布
        fileHits.sort(
                Comparator.comparingInt(FileHitCount::totalHits).reversed()
                        .thenComparing(FileHitCount::filePath)
        );

        // 计算分页信息
        int totalMatches = allResults.size();

        int totalPages = (int) Math.ceil(
                (double) totalMatches / pageSize
        );

        // 使用 long 防止页码乘法溢出
        long offset = (long) (page - 1) * pageSize;

        int fromIndex = offset >= totalMatches
                ? totalMatches
                : (int) offset;

        int toIndex = Math.min(
                fromIndex + pageSize,
                totalMatches
        );

        List<CodeSearchResult> pageResults =
                allResults.subList(fromIndex, toIndex);

        boolean hasNext = page < totalPages;
        SearchCompleteness completeness;

        if (scanResult.truncated()) {
            completeness = SearchCompleteness.TRUNCATED;
        } else if (skippedFiles > 0 || !failedFiles.isEmpty() || fileTruncated) {
            completeness = SearchCompleteness.PARTIAL;
        } else {
            completeness = SearchCompleteness.COMPLETE;
        }
        return new CodeSearchResponse(
                pageResults,
                page,
                pageSize,
                totalMatches,
                totalPages,
                hasNext,
                scannedFiles,
                skippedFiles,
                failedFiles,
                scanResult.truncated(),
                files.size(),
                completeness,
                fileHits.size(),
                fileHits
        );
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

        // 与 searchCode 共用同一套安全校验和同一套换行切分，保证行号一致
        String content = readFile(relativePath);
        String[] lines = content.split("\\R", -1);

        int totalLines = lines.length;
        // 文件末尾的换行会产生一个空元素，不算作真实的一行
        if (totalLines > 1 && lines[totalLines - 1].isEmpty()) {
            totalLines--;
        }

        int fromIndex = start > totalLines ? totalLines : start - 1;
        int toIndex = Math.min(fromIndex + count, totalLines);

        List<CodeLine> snippet = new ArrayList<>(toIndex - fromIndex);
        for (int i = fromIndex; i < toIndex; i++) {
            snippet.add(new CodeLine(i + 1, lines[i]));
        }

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

        int maxFiles = workspaceProperties.getMaxFiles();

        Set<String> excludedDirs = workspaceProperties.getExcludedDirs();

        boolean[] truncated = {false};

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

                        // 如果已经收集满 maxFiles，
                        // 当前这个文件就是第 maxFiles + 1 个文件。
                        if (result.size() >= maxFiles) {
                            truncated[0] = true;
                            return FileVisitResult.TERMINATE;
                        }

                        result.add(root.relativize(file).toString()
                                .replace("\\", "/"));
                    }

                    return FileVisitResult.CONTINUE;
                }
            });

            result.sort(String::compareTo);

            return new WorkspaceFileScanResult(
                    result,
                    maxFiles,
                    truncated[0]
            );

        } catch (IOException e) {
            throw new IllegalStateException(
                    "Failed to scan workspace files", e);
        }
    }
}
