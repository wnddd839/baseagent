package com.baseagent.executor;

import com.baseagent.config.FileSearchConfig;
import com.baseagent.model.SystemManifest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * FileSearchExecutor 单元测试
 */
class FileSearchExecutorTest {

    @TempDir
    Path tempDir;

    private FileSearchExecutor executor;
    private FileSearchConfig config;

    @BeforeEach
    void setUp() {
        config = new FileSearchConfig();
        config.setEnabled(true);
        config.setMaxResults(10);
        config.setMaxFileSizeBytes(1024 * 1024);
        config.setAllowedRoots(List.of(tempDir.toString()));

        executor = new FileSearchExecutor(config);
    }

    @Test
    void shouldReturnManifest() {
        // when
        SystemManifest manifest = executor.getManifest();

        // then
        assertNotNull(manifest);
        assertEquals("file_search", manifest.getId());
        assertEquals("File Search", manifest.getName());
    }

    @Test
    void shouldSupportFileSearchSystem() {
        // when/then
        assertTrue(executor.supports("file_search"));
        assertFalse(executor.supports("other"));
    }

    @Test
    void shouldValidateInput() {
        // when - missing query
        String error = executor.validateInput(Map.of());

        // then
        assertNotNull(error);
        assertTrue(error.toLowerCase().contains("query"));
    }

    @Test
    void shouldSearchFiles() throws Exception {
        // given - create test files
        Files.createTempFile(tempDir, "test", ".txt");
        Files.createTempFile(tempDir, "sample", ".java");

        // when
        com.baseagent.model.SystemExecutionContext context = com.baseagent.model.SystemExecutionContext.builder()
                .input(Map.of("query", "test", "rootDir", tempDir.toString()))
                .build();

        com.baseagent.model.SystemExecutionResult result = executor.execute(context);

        // then
        assertTrue(result.isSuccess());
        assertNotNull(result.getData());

        Map<String, Object> output = result.getData();
        assertTrue((Integer) output.get("totalCount") >= 1);
    }

    @Test
    void shouldFilterByExtension() throws Exception {
        // given
        Files.createTempFile(tempDir, "test", ".txt");
        Files.createTempFile(tempDir, "test", ".java");

        // when
        com.baseagent.model.SystemExecutionContext context = com.baseagent.model.SystemExecutionContext.builder()
                .input(Map.of(
                        "query", "test",
                        "rootDir", tempDir.toString(),
                        "extensions", List.of("txt")
                ))
                .build();

        com.baseagent.model.SystemExecutionResult result = executor.execute(context);

        // then
        assertTrue(result.isSuccess());

        Map<String, Object> output = result.getData();
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> files = (List<Map<String, Object>>) output.get("files");

        assertTrue(files.stream().allMatch(f ->
                f.get("name").toString().endsWith(".txt")));
    }

    @Test
    void shouldLimitResults() throws Exception {
        // given - create many files
        for (int i = 0; i < 20; i++) {
            Files.createTempFile(tempDir, "file" + i, ".txt");
        }

        // when
        com.baseagent.model.SystemExecutionContext context = com.baseagent.model.SystemExecutionContext.builder()
                .input(Map.of(
                        "query", "file",
                        "rootDir", tempDir.toString(),
                        "maxResults", 5
                ))
                .build();

        com.baseagent.model.SystemExecutionResult result = executor.execute(context);

        // then
        assertTrue(result.isSuccess());

        Map<String, Object> output = result.getData();
        assertEquals(5, output.get("totalCount"));
    }

    @Test
    void shouldDenyAccessToUnauthorizedPath() {
        // given - path not in allowed list
        String unauthorizedPath = "/etc/passwd";

        // when
        com.baseagent.model.SystemExecutionContext context = com.baseagent.model.SystemExecutionContext.builder()
                .input(Map.of(
                        "query", "*",
                        "rootDir", unauthorizedPath
                ))
                .build();

        com.baseagent.model.SystemExecutionResult result = executor.execute(context);

        // then
        assertFalse(result.isSuccess());
        assertTrue(result.getErrorMessage().contains("Access denied"));
    }

    @Test
    void shouldReturnEmptyForNonExistentDirectory() {
        // given
        String nonExistent = tempDir.resolve("non-existent").toString();

        // when
        com.baseagent.model.SystemExecutionContext context = com.baseagent.model.SystemExecutionContext.builder()
                .input(Map.of(
                        "query", "*",
                        "rootDir", nonExistent
                ))
                .build();

        com.baseagent.model.SystemExecutionResult result = executor.execute(context);

        // then
        assertTrue(result.isSuccess());

        Map<String, Object> output = result.getData();
        assertEquals(0, output.get("totalCount"));
    }

    // ==================== 边界条件测试 ====================

    @Test
    void shouldReturnFailureForNullInput() {
        // given
        com.baseagent.model.SystemExecutionContext context = com.baseagent.model.SystemExecutionContext.builder()
                .input(null)
                .build();

        // when
        com.baseagent.model.SystemExecutionResult result = executor.execute(context);

        // then
        assertFalse(result.isSuccess());
        assertEquals("VALIDATION_ERROR", result.getErrorCode());
    }

    @Test
    void shouldReturnFailureForEmptyQuery() {
        // given
        com.baseagent.model.SystemExecutionContext context = com.baseagent.model.SystemExecutionContext.builder()
                .input(Map.of("query", ""))
                .build();

        // when
        com.baseagent.model.SystemExecutionResult result = executor.execute(context);

        // then
        assertFalse(result.isSuccess());
        assertEquals("VALIDATION_ERROR", result.getErrorCode());
    }

    @Test
    void shouldReturnFailureForBlankQuery() {
        // given
        com.baseagent.model.SystemExecutionContext context = com.baseagent.model.SystemExecutionContext.builder()
                .input(Map.of("query", "   "))
                .build();

        // when
        com.baseagent.model.SystemExecutionResult result = executor.execute(context);

        // then
        assertFalse(result.isSuccess());
        assertEquals("VALIDATION_ERROR", result.getErrorCode());
    }

    @Test
    void shouldHandleEmptyInputMap() {
        // given
        com.baseagent.model.SystemExecutionContext context = com.baseagent.model.SystemExecutionContext.builder()
                .input(Map.of())
                .build();

        // when
        com.baseagent.model.SystemExecutionResult result = executor.execute(context);

        // then
        assertFalse(result.isSuccess());
    }

    @Test
    void shouldUseDefaultMaxResults() throws Exception {
        // given - create test file
        Files.createTempFile(tempDir, "test", ".txt");

        // when - no maxResults specified
        com.baseagent.model.SystemExecutionContext context = com.baseagent.model.SystemExecutionContext.builder()
                .input(Map.of("query", "test", "rootDir", tempDir.toString()))
                .build();

        com.baseagent.model.SystemExecutionResult result = executor.execute(context);

        // then
        assertTrue(result.isSuccess());
        assertNotNull(result.getData());
    }

    @Test
    void shouldHandleSpecialCharactersInQuery() throws Exception {
        // given
        Files.createTempFile(tempDir, "test-file", ".txt");

        // when - query with special regex characters
        com.baseagent.model.SystemExecutionContext context = com.baseagent.model.SystemExecutionContext.builder()
                .input(Map.of(
                        "query", "test.*",
                        "rootDir", tempDir.toString()
                ))
                .build();

        com.baseagent.model.SystemExecutionResult result = executor.execute(context);

        // then
        assertTrue(result.isSuccess());
    }

    @Test
    void shouldSkipHiddenDirectoriesWhenConfigured() throws Exception {
        // given
        Path hiddenDir = tempDir.resolve(".hidden");
        Files.createDirectory(hiddenDir);
        Files.createTempFile(hiddenDir, "secret", ".txt");

        config.setIncludeHidden(false);

        // when
        com.baseagent.model.SystemExecutionContext context = com.baseagent.model.SystemExecutionContext.builder()
                .input(Map.of(
                        "query", "secret",
                        "rootDir", tempDir.toString()
                ))
                .build();

        com.baseagent.model.SystemExecutionResult result = executor.execute(context);

        // then
        assertTrue(result.isSuccess());
        Map<String, Object> output = result.getData();
        // Should not find files in hidden directory
        assertEquals(0, output.get("totalCount"));
    }

    @Test
    void shouldIncludeHiddenDirectoriesWhenConfigured() throws Exception {
        // given
        Path hiddenDir = tempDir.resolve(".hidden");
        Files.createDirectory(hiddenDir);
        Files.createTempFile(hiddenDir, "secret", ".txt");

        config.setIncludeHidden(true);

        // when
        com.baseagent.model.SystemExecutionContext context = com.baseagent.model.SystemExecutionContext.builder()
                .input(Map.of(
                        "query", "secret",
                        "rootDir", tempDir.toString()
                ))
                .build();

        com.baseagent.model.SystemExecutionResult result = executor.execute(context);

        // then
        assertTrue(result.isSuccess());
        Map<String, Object> output = result.getData();
        assertTrue((Integer) output.get("totalCount") >= 1);
    }

    @Test
    void shouldSearchWithNoExtensionsFilter() throws Exception {
        // given
        Files.createTempFile(tempDir, "test", ".txt");
        Files.createTempFile(tempDir, "test", ".java");

        // when - extensions is null
        com.baseagent.model.SystemExecutionContext context = com.baseagent.model.SystemExecutionContext.builder()
                .input(Map.of(
                        "query", "test",
                        "rootDir", tempDir.toString()
                ))
                .build();

        com.baseagent.model.SystemExecutionResult result = executor.execute(context);

        // then
        assertTrue(result.isSuccess());
        Map<String, Object> output = result.getData();
        assertEquals(2, output.get("totalCount"));
    }

    @Test
    void shouldSearchWithExtensionsWithDot() throws Exception {
        // given - extensions with leading dot
        Files.createTempFile(tempDir, "test", ".txt");
        Files.createTempFile(tempDir, "test", ".java");

        // when
        com.baseagent.model.SystemExecutionContext context = com.baseagent.model.SystemExecutionContext.builder()
                .input(Map.of(
                        "query", "test",
                        "rootDir", tempDir.toString(),
                        "extensions", List.of(".txt")
                ))
                .build();

        com.baseagent.model.SystemExecutionResult result = executor.execute(context);

        // then
        assertTrue(result.isSuccess());
        Map<String, Object> output = result.getData();
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> files = (List<Map<String, Object>>) output.get("files");
        assertTrue(files.stream().allMatch(f -> f.get("name").toString().endsWith(".txt")));
    }

    @Test
    void shouldReturnManifestWithCorrectSchema() {
        // when
        SystemManifest manifest = executor.getManifest();

        // then
        assertNotNull(manifest.getInputSchema());
        assertNotNull(manifest.getOutputSchema());
        assertEquals("file_search", manifest.getId());
        assertEquals(SystemManifest.RISK_LOW, manifest.getRiskLevel());
    }

    @Test
    void shouldValidateInputWithQuery() {
        // when
        String error = executor.validateInput(Map.of("query", "test"));

        // then
        assertNull(error);
    }

    @Test
    void shouldHandleExcludePatterns() throws Exception {
        // given - create files in different directories
        Path subDir = tempDir.resolve("target");
        Files.createDirectory(subDir);
        Files.createTempFile(subDir, "build", ".txt");
        Files.createTempFile(tempDir, "source", ".txt");

        // Configure exclude pattern
        config.setExcludedPatterns(List.of(".*target.*"));

        // when
        com.baseagent.model.SystemExecutionContext context = com.baseagent.model.SystemExecutionContext.builder()
                .input(Map.of(
                        "query", ".*",
                        "rootDir", tempDir.toString()
                ))
                .build();

        com.baseagent.model.SystemExecutionResult result = executor.execute(context);

        // then
        assertTrue(result.isSuccess());
        Map<String, Object> output = result.getData();
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> files = (List<Map<String, Object>>) output.get("files");
        assertTrue(files.stream().noneMatch(f -> f.get("path").toString().contains("target")));
    }

    @Test
    void shouldMatchFilesByFullPath() throws Exception {
        // given
        Files.createTempFile(tempDir, "test", ".txt");

        // when - query that might match full path
        com.baseagent.model.SystemExecutionContext context = com.baseagent.model.SystemExecutionContext.builder()
                .input(Map.of(
                        "query", tempDir.getFileName().toString(),
                        "rootDir", tempDir.toString()
                ))
                .build();

        com.baseagent.model.SystemExecutionResult result = executor.execute(context);

        // then
        assertTrue(result.isSuccess());
    }

    @Test
    void shouldReturnSearchTimeInResult() throws Exception {
        // given
        Files.createTempFile(tempDir, "test", ".txt");

        // when
        com.baseagent.model.SystemExecutionContext context = com.baseagent.model.SystemExecutionContext.builder()
                .input(Map.of("query", "test", "rootDir", tempDir.toString()))
                .build();

        com.baseagent.model.SystemExecutionResult result = executor.execute(context);

        // then
        assertTrue(result.isSuccess());
        Map<String, Object> output = result.getData();
        assertNotNull(output.get("searchTimeMs"));
        assertTrue((Long) output.get("searchTimeMs") >= 0);
    }

    @Test
    void shouldUseContextTimeoutWhenProvided() throws Exception {
        // given
        Files.createTempFile(tempDir, "test", ".txt");

        // when - provide timeout in context
        com.baseagent.model.SystemExecutionContext context = com.baseagent.model.SystemExecutionContext.builder()
                .input(Map.of("query", "test", "rootDir", tempDir.toString()))
                .timeoutSeconds(60)
                .build();

        com.baseagent.model.SystemExecutionResult result = executor.execute(context);

        // then
        assertTrue(result.isSuccess());
    }
}
