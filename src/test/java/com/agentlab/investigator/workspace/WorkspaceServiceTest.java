package com.agentlab.investigator.workspace;


import com.agentlab.investigator.workspace.models.CodeSearchResult;
import com.agentlab.investigator.workspace.models.CodeSearchResponse;
import com.agentlab.investigator.workspace.models.CodeSnippetResponse;
import com.agentlab.investigator.workspace.models.MatchMode;
import com.agentlab.investigator.workspace.models.MatchType;
import com.agentlab.investigator.workspace.models.SearchCompleteness;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.*;

class WorkspaceServiceTest {

//    @TempDir
//    Path workspaceRoot;
//    @TempDir
//    Path outsideRoot;
//    private WorkspaceService workspaceService;
//
//    @BeforeEach
//    void setUp() {
//        WorkspaceProperties properties = new WorkspaceProperties();
//
//        properties.setRootPath(workspaceRoot.toString());
//
//        properties.setAllowedExtensions(Set.of(
//                ".java", ".yml", ".yaml", ".json"
//        ));
//
//        properties.setSensitiveFiles(Set.of(
//                ".env", "credentials.json",
//                "id_rsa", "id_ed25519"
//        ));
//
//        properties.setSensitiveDirs(Set.of("secrets"));
//
//        workspaceService = new WorkspaceService(properties);
//    }
//
//    @Test
//    void shouldReadJavaFile() throws IOException {
//        // 准备测试文件
//        Path file = workspaceRoot.resolve("TestService.java");
//        Files.writeString(file, "public class TestService {}");
//
//        // 调用被测试的方法
//        String content = workspaceService.readFile("TestService.java");
//
//        // 验证结果
//        assertEquals("public class TestService {}", content);
//    }
//
//    @Test
//    void shouldRejectSensitiveDirectory() throws IOException {
//        Path dir = Files.createDirectories(
//                workspaceRoot.resolve("secrets")
//        );
//
//        Files.writeString(dir.resolve("config.yml"), "password: 123");
//
//        assertThrows(SecurityException.class, () ->
//                workspaceService.readFile("secrets/config.yml")
//        );
//    }
//
//    @Test
//    void shouldRejectEnvFile() throws IOException {
//        Files.writeString(
//                workspaceRoot.resolve(".env.production"),
//                "API_KEY=secret"
//        );
//
//        assertThrows(SecurityException.class, () ->
//                workspaceService.readFile(".env.production")
//        );
//    }
//
//    @Test
//    void shouldRejectDisallowedExtension() throws IOException {
//        Files.writeString(
//                workspaceRoot.resolve("notes.txt"),
//                "test"
//        );
//
//        assertThrows(SecurityException.class, () ->
//                workspaceService.readFile("notes.txt")
//        );
//    }
//
//    @Test
//    void shouldRejectPathTraversal() {
//        assertThrows(SecurityException.class, () ->
//                workspaceService.readFile("../outside.yml")
//        );
//    }
//    @Test
//    void shouldRejectCredentialsJson() throws IOException {
//        Files.writeString(
//                workspaceRoot.resolve("credentials.json"),
//                "{\"password\":\"123456\"}"
//        );
//
//        assertThrows(SecurityException.class, () ->
//                workspaceService.readFile("credentials.json")
//        );
//    }
//    @Test
//    void shouldRejectOversizedFile() throws IOException {
//        Path file = workspaceRoot.resolve("large.java");
//
//        Files.write(file, new byte[1024 * 1024 + 1]);
//
//        assertThrows(SecurityException.class, () ->
//                workspaceService.readFile("large.java")
//        );
//    }
//    @Test
//    void shouldRejectSymbolicLinkOutsideWorkspace() throws IOException {
//
//        // 1. 在 Workspace 外部创建一个真实文件
//        Path outsideFile = outsideRoot.resolve("Outside.java");
//        Files.writeString(outsideFile, "public class Outside {}");
//
//        // 2. 在 Workspace 内创建一个指向外部文件的符号链接
//        Path link = workspaceRoot.resolve("linked.java");
//
//        try {
//            Files.createSymbolicLink(link, outsideFile);
//        } catch (IOException | UnsupportedOperationException | SecurityException e) {
//            // Windows 可能因为权限限制而无法创建符号链接
//            org.junit.jupiter.api.Assumptions.assumeTrue(
//                    false, "当前环境不支持创建符号链接：" + e.getMessage()
//            );
//            return;
//        }
//
//        // 3. 尝试读取符号链接，预期被安全机制拒绝
//        assertThrows(SecurityException.class, () ->
//                workspaceService.readFile("linked.java")
//        );
//    }
//    @Test
//    void shouldFindKeywordInJavaFile() throws IOException {
//        // 准备测试文件
//        Path file = workspaceRoot.resolve("CustomerService.java");
//
//        Files.writeString(file,
//                "public class CustomerService {\n" +
//                        "    private Long customerId;\n" +
//                        "    public void query() {}\n" +
//                        "}\n"
//        );
//
//        // 搜索关键词
//        List<CodeSearchResult> results =
//                workspaceService.searchCode("customerId", ".");
//
//        // 验证结果
//        assertEquals(1, results.size());
//        assertEquals("CustomerService.java", results.get(0).filePath());
//        assertEquals(2, results.get(0).lineNumber());
//        assertTrue(results.get(0).lineContent().contains("customerId"));
//    }
//    @Test
//    void shouldReturnEmptyWhenKeywordNotFound() throws IOException {
//        Path file = workspaceRoot.resolve("CustomerService.java");
//
//        Files.writeString(file,
//                "public class CustomerService {\n" +
//                        "    private Long customerId;\n" +
//                        "}\n"
//        );
//
//        List<CodeSearchResult> results =
//                workspaceService.searchCode("orderId", ".");
//
//        assertTrue(results.isEmpty());
//    }
//    @Test
//    void shouldLimitSearchResultsTo50() throws IOException {
//
//        // 创建 60 个都包含 customerId 的 Java 文件
//        for (int i = 0; i < 60; i++) {
//            Path file = workspaceRoot.resolve("Test" + i + ".java");
//
//            Files.writeString(
//                    file,
//                    "public class Test" + i + " {\n" +
//                            "    private Long customerId;\n" +
//                            "}\n"
//            );
//        }
//
//        // 执行搜索
//        List<CodeSearchResult> results =
//                workspaceService.searchCode("customerId", ".");
//
//        // 验证最多返回 50 条
//        assertEquals(50, results.size());
//    }
@TempDir
Path tempDir;
    @Test
    void searchCode_shouldReturnAllResultsAcrossPages() throws IOException {

        // 1. 创建测试文件
        Path javaFile = tempDir.resolve("CustomerService.java");

        List<String> lines = IntStream.rangeClosed(1, 237)
                .mapToObj(i -> "customer-" + i)
                .toList();

        Files.writeString(
                javaFile,
                String.join("\n", lines),
                StandardCharsets.UTF_8
        );

        // 2. 创建 WorkspaceService
        WorkspaceService service = newService(tempDir, 1000);

        // 3. 分别获取五页
        List<CodeSearchResult> allResults = new ArrayList<>();

        for (int page = 1; page <= 5; page++) {

            CodeSearchResponse response =
                    service.searchCode("customer", ".", page, 50, MatchMode.LITERAL);

            allResults.addAll(response.results());

            assertEquals(237, response.totalMatches());
            assertEquals(5, response.totalPages());
            assertEquals(page, response.page());

            if (page < 5) {
                assertTrue(response.hasNext());
            } else {
                assertFalse(response.hasNext());
            }
        }

        // 4. 验证总结果数量
        assertEquals(237, allResults.size());

        // 5. 验证没有重复结果
        Set<String> uniqueResults = allResults.stream()
                .map(r -> r.filePath() + ":" + r.lineNumber())
                .collect(Collectors.toSet());

        assertEquals(237, uniqueResults.size());

        // 6. 验证没有遗漏行
        for (int i = 1; i <= 237; i++) {
            assertTrue(
                    uniqueResults.contains("CustomerService.java:" + i),
                    "Missing line: " + i
            );
        }

        // 7. 验证每页数量
        assertEquals(50, service.searchCode("customer", ".", 1, 50, MatchMode.LITERAL)
                .results().size());

        assertEquals(37, service.searchCode("customer", ".", 5, 50, MatchMode.LITERAL)
                .results().size());
        System.out.println("========== 分页测试结果 ==========");
        System.out.println("总命中数量：" + allResults.size());
        System.out.println("去重后数量：" + uniqueResults.size());

        for (int page = 1; page <= 5; page++) {
            CodeSearchResponse response =
                    service.searchCode("customer", ".", page, 50, MatchMode.LITERAL);

            System.out.println(
                    "第 " + page + " 页，返回 "
                            + response.results().size()
                            + " 条，是否有下一页："
                            + response.hasNext()
            );
        }

        System.out.println("================================");
    }

    private static WorkspaceService newService(Path root, int maxHitsPerFile) {
        return newService(root, maxHitsPerFile, 200);
    }

    private static WorkspaceService newService(Path root, int maxHitsPerFile, int maxFiles) {
        WorkspaceProperties properties = new WorkspaceProperties();
        properties.setRootPath(root.toString());
        properties.setMaxFiles(maxFiles);
        properties.setMaxHitsPerFile(maxHitsPerFile);
        properties.setAllowedExtensions(Set.of(".java", ".xml", ".yml", ".sql"));
        properties.setExcludedDirs(Set.of());
        properties.setSensitiveFiles(Set.of());
        properties.setSensitiveDirs(Set.of());
        return new WorkspaceService(properties);
    }

    @Test
    void searchCode_shouldClassifyHitsAndPutDeclarationsFirst() throws IOException {
        Files.writeString(tempDir.resolve("AController.java"), """
                import com.xx.OrderService;
                // OrderService handles orders
                public class OrderController {
                    private final OrderService orderService;
                    public void pay() {
                        orderService.pay(null);
                    }
                }
                """);
        Files.writeString(tempDir.resolve("OrderService.java"), """
                package com.xx.order;

                public interface OrderService {
                    void pay(String orderId);
                }
                """);
        Files.writeString(tempDir.resolve("OrderMapper.xml"), """
                <mapper>
                    <select id="pay" resultType="Order">
                        select * from t_order
                    </select>
                </mapper>
                """);
        Files.writeString(tempDir.resolve("schema.sql"), """
                create table Order (
                    id bigint
                );
                """);
        Files.writeString(tempDir.resolve("app.yml"), """
                Order:
                  enabled: true
                """);

        WorkspaceService service = newService(tempDir, 50);
        List<CodeSearchResult> results =
                service.searchCode("order", ".", 1, 50, MatchMode.LITERAL).results();

        Map<String, MatchType> byKey = results.stream()
                .collect(Collectors.toMap(
                        r -> r.filePath() + ":" + r.lineNumber(),
                        CodeSearchResult::matchType));

        assertEquals(MatchType.IMPORT, byKey.get("AController.java:1"));
        assertEquals(MatchType.COMMENT, byKey.get("AController.java:2"));
        assertEquals(MatchType.DECLARATION, byKey.get("AController.java:3"));
        assertEquals(MatchType.DECLARATION, byKey.get("AController.java:4"));
        assertEquals(MatchType.USAGE, byKey.get("AController.java:6"));
        assertEquals(MatchType.IMPORT, byKey.get("OrderService.java:1"));
        assertEquals(MatchType.DECLARATION, byKey.get("OrderService.java:3"));
        assertEquals(MatchType.DECLARATION, byKey.get("OrderMapper.xml:2"));
        assertEquals(MatchType.USAGE, byKey.get("OrderMapper.xml:3"));
        assertEquals(MatchType.DECLARATION, byKey.get("schema.sql:1"));
        assertEquals(MatchType.DECLARATION, byKey.get("app.yml:1"));

        List<Integer> orders = results.stream()
                .map(r -> r.matchType().getOrder()).toList();
        assertEquals(orders.stream().sorted().toList(), orders,
                "results must be sorted by matchType weight");

        assertEquals(MatchType.DECLARATION, results.get(0).matchType());
    }

    @Test
    void searchCode_shouldCapHitsPerFileAndReportDistribution() throws IOException {
        List<String> many = IntStream.rangeClosed(1, 30)
                .mapToObj(i -> "customer-" + i).toList();
        Files.writeString(tempDir.resolve("Big.java"), String.join("\n", many));
        Files.writeString(tempDir.resolve("Small.java"), "customer\nfoo\ncustomer\n");

        CodeSearchResponse response =
                newService(tempDir, 20).searchCode("customer", ".", 1, 100, MatchMode.LITERAL);

        assertEquals(20, response.results().stream()
                .filter(r -> r.filePath().equals("Big.java")).count());
        assertEquals(2, response.results().stream()
                .filter(r -> r.filePath().equals("Small.java")).count());
        assertEquals(22, response.totalMatches());
        assertEquals(2, response.matchedFiles());
        assertEquals(SearchCompleteness.PARTIAL, response.completeness());

        assertEquals("Big.java", response.fileHits().get(0).filePath());
        assertEquals(30, response.fileHits().get(0).totalHits());
        assertEquals(20, response.fileHits().get(0).returnedHits());
        assertEquals("Small.java", response.fileHits().get(1).filePath());
        assertEquals(2, response.fileHits().get(1).returnedHits());
    }

    @Test
    void searchCode_wholeWordShouldNotMatchLongerIdentifiers() throws IOException {
        Files.writeString(tempDir.resolve("Repo.java"), """
                public class Repo {
                    public Order getOrder(Long id) {}
                    public List<Order> getOrderList() {}
                    public Order getOrderById(Long id) {}
                    public void x() { getOrder(1L); }
                }
                """);

        WorkspaceService service = newService(tempDir, 50);

        assertEquals(4, service.searchCode("getOrder", ".", 1, 50, MatchMode.LITERAL)
                .totalMatches());
        assertEquals(2, service.searchCode("getOrder", ".", 1, 50, MatchMode.WHOLE_WORD)
                .totalMatches());

        assertEquals(MatchType.DECLARATION, service
                .searchCode("getOrder", ".", 1, 50, MatchMode.WHOLE_WORD)
                .results().get(0).matchType());
    }

    @Test
    void searchCode_regexModeShouldCompileKeywordAndRejectInvalidPattern() throws IOException {
        Files.writeString(tempDir.resolve("Repo.java"), """
                public Order findByStatusAndId(Long id) {}
                public Order findByStatus(Long id) {}
                """);

        WorkspaceService service = newService(tempDir, 50);

        assertEquals(2, service.searchCode("findByStatus(AndId)?\\s*\\(", ".", 1, 50, MatchMode.REGEX)
                .totalMatches());
        assertEquals(1, service.searchCode("findByStatus\\s*\\(", ".", 1, 50, MatchMode.REGEX)
                .totalMatches());
        assertThrows(IllegalArgumentException.class, () ->
                service.searchCode("findByStatus(", ".", 1, 50, MatchMode.REGEX));
    }

    @Test
    void searchCode_shouldKeepIndentAndSkipFilesWithoutKeyword() throws IOException {
        Files.writeString(tempDir.resolve("A.java"), """
                public class A {
                    public void a() {
                        if (true) {
                            customer();
                        }
                    }
                }
                """);
        Files.writeString(tempDir.resolve("B.java"), "nothing relevant here\n");

        CodeSearchResponse response =
                newService(tempDir, 50).searchCode("customer", ".", 1, 50, MatchMode.LITERAL);

        assertEquals(1, response.totalMatches());
        assertEquals(1, response.matchedFiles());
        assertEquals(12, response.results().get(0).indent());
        assertEquals("customer();", response.results().get(0).lineContent());
        assertEquals(SearchCompleteness.COMPLETE, response.completeness());
    }

    @Test
    void readCodeLines_shouldReturnRangeWithLineNumbersAndIndentation() throws IOException {
        Files.writeString(tempDir.resolve("Svc.java"), """
                line1
                    line2 indented
                line3
                line4
                line5
                line6
                line7
                """);
        WorkspaceService service = newService(tempDir, 20);

        CodeSnippetResponse snippet = service.readCodeLines("Svc.java", 2, 3);

        assertEquals("Svc.java", snippet.filePath());
        assertEquals(2, snippet.startLine());
        assertEquals(4, snippet.endLine());
        assertEquals(7, snippet.totalLines());
        assertEquals(3, snippet.lines().size());
        assertEquals(2, snippet.lines().get(0).lineNumber());
        assertEquals("    line2 indented", snippet.lines().get(0).content());
        assertTrue(snippet.hasMoreBefore());
        assertTrue(snippet.hasMoreAfter());

        // searchCode 的行号必须能直接用于 readCode
        CodeSearchResult hit = service
                .searchCode("line3", ".", 1, 10, MatchMode.LITERAL)
                .results().get(0);
        assertEquals(3, hit.lineNumber());
        assertEquals(hit.lineContent(),
                service.readCodeLines("Svc.java", hit.lineNumber(), 1)
                        .lines().get(0).content().trim());
    }

    @Test
    void readCodeLines_shouldClampCountAndRangeToFile() throws IOException {
        Files.writeString(tempDir.resolve("Big.java"),
                IntStream.rangeClosed(1, 250).mapToObj(String::valueOf)
                        .collect(Collectors.joining("\n")));
        WorkspaceService service = newService(tempDir, 20);

        // lineCount 超过上限 200 时被截断
        CodeSnippetResponse head = service.readCodeLines("Big.java", 1, 1000);
        assertEquals(200, head.lines().size());
        assertEquals(1, head.lines().get(0).lineNumber());
        assertEquals("1", head.lines().get(0).content());
        assertFalse(head.hasMoreBefore());
        assertTrue(head.hasMoreAfter());

        // 范围超出文件末尾时截到最后一行
        CodeSnippetResponse tail = service.readCodeLines("Big.java", 245, 50);
        assertEquals(245, tail.startLine());
        assertEquals(250, tail.endLine());
        assertEquals(6, tail.lines().size());
        assertEquals("250", tail.lines().get(5).content());
        assertFalse(tail.hasMoreAfter());

        // startLine 超出文件长度：返回空，但告知总行数
        CodeSnippetResponse beyond = service.readCodeLines("Big.java", 300, 10);
        assertTrue(beyond.lines().isEmpty());
        assertEquals(250, beyond.totalLines());

        // startLine / lineCount 为空时默认 1 起、50 行
        CodeSnippetResponse defaults = service.readCodeLines("Big.java", null, null);
        assertEquals(1, defaults.startLine());
        assertEquals(50, defaults.endLine());

        assertThrows(IllegalArgumentException.class,
                () -> service.readCodeLines("Big.java", 0, 10));
        assertThrows(IllegalArgumentException.class,
                () -> service.readCodeLines("Big.java", 1, 0));
    }

    @Test
    void readCodeLines_shouldReuseReadFileSecurityChecks() throws IOException {
        Files.createDirectories(tempDir.resolve("secrets"));
        Files.writeString(tempDir.resolve("secrets/config.java"), "x");
        Files.writeString(tempDir.resolve("notes.txt"), "x");

        WorkspaceProperties properties = new WorkspaceProperties();
        properties.setRootPath(tempDir.toString());
        properties.setAllowedExtensions(Set.of(".java"));
        properties.setSensitiveFiles(Set.of());
        properties.setSensitiveDirs(Set.of("secrets"));
        WorkspaceService service = new WorkspaceService(properties);

        assertThrows(SecurityException.class,
                () -> service.readCodeLines("secrets/config.java", 1, 10));
        assertThrows(SecurityException.class,
                () -> service.readCodeLines("../outside.java", 1, 10));
        assertThrows(SecurityException.class,
                () -> service.readCodeLines("notes.txt", 1, 10));
    }

    @Test
    void searchCode_shouldKeepDeclarationWhenEarlierUsagesExceedCap() throws IOException {
        StringBuilder source = new StringBuilder();
        for (int i = 1; i <= 25; i++) {
            source.append("customer use ").append(i).append('\n');
        }
        source.append("public void customer() {}\n");
        Files.writeString(tempDir.resolve("Big.java"), source.toString());

        CodeSearchResponse response = newService(tempDir, 1)
                .searchCode("customer", ".", 1, 50, MatchMode.LITERAL);

        assertEquals(1, response.results().size());
        assertEquals(26, response.results().get(0).lineNumber());
        assertEquals(MatchType.DECLARATION, response.results().get(0).matchType());
        assertEquals(26, response.fileHits().get(0).totalHits());
        assertEquals(1, response.fileHits().get(0).returnedHits());
        assertEquals(SearchCompleteness.PARTIAL, response.completeness());
    }

    @Test
    void searchCode_shouldReturnChildDirectoriesWhenTreeExceedsLimit() throws IOException {
        Files.writeString(tempDir.resolve("Root.java"), "customer root");
        Files.createDirectories(tempDir.resolve("orders"));
        Files.createDirectories(tempDir.resolve("payments"));
        Files.writeString(tempDir.resolve("orders/Order.java"), "customer order");
        Files.writeString(tempDir.resolve("payments/Pay.java"), "customer pay");

        WorkspaceService service = newService(tempDir, 20, 2);
        CodeSearchResponse wide = service.searchCode("customer", ".", 1, 50, MatchMode.LITERAL);

        assertEquals(SearchCompleteness.TRUNCATED, wide.completeness());
        assertTrue(wide.scanTruncated());
        assertEquals(1, wide.totalMatches());
        assertEquals("Root.java", wide.results().get(0).filePath());
        assertEquals(3, wide.discoveredFiles());
        assertEquals(1, wide.scannedFiles());
        assertEquals(List.of("orders", "payments"), wide.directories().stream()
                .map(dir -> dir.path()).toList());
        assertEquals(List.of(1, 1), wide.directories().stream()
                .map(dir -> dir.fileCount()).toList());

        CodeSearchResponse orders = service.searchCode("customer", "orders", 1, 50, MatchMode.LITERAL);
        assertEquals(SearchCompleteness.COMPLETE, orders.completeness());
        assertEquals(1, orders.totalMatches());
        assertEquals("orders/Order.java", orders.results().get(0).filePath());
        assertTrue(orders.directories().isEmpty());
    }

    @Test
    void searchCode_shouldSearchFlatDirectoryEvenWhenFileCountExceedsLimit() throws IOException {
        Files.writeString(tempDir.resolve("A.java"), "customer a");
        Files.writeString(tempDir.resolve("B.java"), "customer b");
        Files.writeString(tempDir.resolve("C.java"), "customer c");

        CodeSearchResponse response = newService(tempDir, 20, 2)
                .searchCode("customer", ".", 1, 50, MatchMode.LITERAL);

        assertEquals(SearchCompleteness.COMPLETE, response.completeness());
        assertFalse(response.scanTruncated());
        assertEquals(3, response.totalMatches());
        assertEquals(3, response.scannedFiles());
        assertTrue(response.directories().isEmpty());
    }

    @Test
    void searchAndRead_shouldReachLinesBeyondOneMegabyte() throws IOException {
        StringBuilder source = new StringBuilder("public class Huge {\n");
        while (source.length() <= 1024 * 1024) {
            source.append("// pad\n");
        }
        source.append("customer marker\n");
        Files.writeString(tempDir.resolve("Huge.java"), source.toString());

        WorkspaceService service = newService(tempDir, 20);
        assertThrows(SecurityException.class, () -> service.readFile("Huge.java"));

        CodeSearchResponse response =
                service.searchCode("customer", ".", 1, 20, MatchMode.LITERAL);
        assertEquals(1, response.totalMatches());
        int lineNumber = response.results().get(0).lineNumber();
        assertTrue(lineNumber > 2);

        CodeSnippetResponse snippet = service.readCodeLines("Huge.java", lineNumber, 1);
        assertEquals("customer marker", snippet.lines().get(0).content());
        assertEquals(lineNumber, snippet.totalLines());
        assertFalse(snippet.hasMoreAfter());
    }
}
