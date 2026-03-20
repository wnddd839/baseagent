package com.baseagent.executor;

import com.baseagent.config.FileSearchConfig;
import com.baseagent.model.SystemExecutionContext;
import com.baseagent.model.SystemExecutionResult;
import com.baseagent.model.SystemManifest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.file.*;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;

/**
 * 文件搜索 System 执行器
 * 提供本地文件系统搜索能力
 */
@Component
@Slf4j
@EnableConfigurationProperties(FileSearchConfig.class)
public class FileSearchExecutor extends AbstractSystemExecutor {

    private final FileSearchConfig config;
    private final SystemManifest manifest;

    public FileSearchExecutor(FileSearchConfig fileSearchConfig) {
        this.config = fileSearchConfig;

        // 创建 file_search system 清单
        this.manifest = SystemManifest.builder()
                .id("file_search")
                .name("File Search")
                .description("Search for files in local filesystem with pattern matching")
                .mode(SystemManifest.MODE_JSON_FILE)
                .riskLevel(SystemManifest.RISK_LOW)
                .timeoutSeconds(config.getTimeoutSeconds())
                .inputSchema(Map.of(
                        "type", "object",
                        "properties", Map.of(
                                "query", Map.of(
                                        "type", "string",
                                        "description", "Search query or file pattern (e.g., *.java, **/*.txt)"
                                ),
                                "rootDir", Map.of(
                                        "type", "string",
                                        "description", "Root directory to search from"
                                ),
                                "maxResults", Map.of(
                                        "type", "integer",
                                        "description", "Maximum number of results",
                                        "default", 100
                                ),
                                "includeContent", Map.of(
                                        "type", "boolean",
                                        "description", "Whether to include file content in results",
                                        "default", false
                                ),
                                "extensions", Map.of(
                                        "type", "array",
                                        "description", "File extensions to filter (e.g., [\"java\", \"xml\"])",
                                        "items", Map.of("type", "string")
                                )
                        ),
                        "required", List.of("query")
                ))
                .outputSchema(Map.of(
                        "type", "object",
                        "properties", Map.of(
                                "files", Map.of(
                                        "type", "array",
                                        "items", Map.of("type", "object")
                                ),
                                "totalCount", Map.of("type", "integer"),
                                "searchTimeMs", Map.of("type", "integer")
                        )
                ))
                .build();
    }

    @Override
    public SystemManifest getManifest() {
        return manifest;
    }

    @Override
    public SystemExecutionResult execute(SystemExecutionContext context) {
        long startTime = System.currentTimeMillis();

        preExecute(context);

        Map<String, Object> inputs = context.getInput();

        // 验证输入
        String validationError = validateInput(inputs);
        if (validationError != null) {
            return SystemExecutionResult.failure("VALIDATION_ERROR", validationError);
        }

        try {
            // 提取参数
            String query = extractString(inputs, "query", "");
            String rootDir = extractString(inputs, "rootDir", getDefaultRootDir());
            int maxResults = extractInt(inputs, "maxResults", config.getMaxResults());
            boolean includeContent = extractBoolean(inputs, "includeContent", false);
            List<String> extensions = extractStringList(inputs, "extensions");

            // 安全检查：验证根目录
            if (!isPathAllowed(rootDir)) {
                return SystemExecutionResult.failure("SECURITY_ERROR",
                        "Access denied: path not in allowed list: " + rootDir);
            }

            // 执行搜索
            List<Map<String, Object>> results = searchFiles(
                    rootDir, query, maxResults, includeContent, extensions);

            long searchTime = System.currentTimeMillis() - startTime;

            // 构建结果
            Map<String, Object> output = new HashMap<>();
            output.put("files", results);
            output.put("totalCount", results.size());
            output.put("searchTimeMs", searchTime);

            Map<String, Object> metadata = new HashMap<>();
            metadata.put("rootDir", rootDir);
            metadata.put("query", query);

            return SystemExecutionResult.success(manifest.getId(), output, searchTime);

        } catch (Exception e) {
            log.error("File search failed: {}", e.getMessage(), e);
            return handleException(context, e);
        }
    }

    @Override
    public String validateInput(Map<String, Object> input) {
        String parentValidation = super.validateInput(input);
        if (parentValidation != null) {
            return parentValidation;
        }

        if (input == null) {
            return "Input cannot be null";
        }

        // 检查 query 参数
        String query = extractString(input, "query", null);
        if (query == null || query.isBlank()) {
            return "Query is required";
        }

        return null;
    }

    private List<Map<String, Object>> searchFiles(String rootDir, String query,
                                                   int maxResults, boolean includeContent,
                                                   List<String> extensions) throws IOException {
        List<Map<String, Object>> results = new ArrayList<>();
        AtomicInteger count = new AtomicInteger(0);

        Path rootPath = Paths.get(rootDir);
        if (!Files.exists(rootPath) || !Files.isDirectory(rootPath)) {
            log.warn("Root directory does not exist or is not a directory: {}", rootDir);
            return results;
        }

        // 构建文件过滤器和搜索匹配器
        String pattern = query.replace("*", ".*").replace("?", ".");

        Files.walkFileTree(rootPath, EnumSet.of(FileVisitOption.FOLLOW_LINKS),
                Integer.MAX_VALUE, new SimpleFileVisitor<Path>() {

            @Override
            public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) throws IOException {
                if (count.get() >= maxResults) {
                    return FileVisitResult.TERMINATE;
                }

                // 跳过不符合条件的情况
                if (!isFileAllowed(file)) {
                    return FileVisitResult.CONTINUE;
                }

                // 检查扩展名过滤
                if (extensions != null && !extensions.isEmpty()) {
                    String ext = getFileExtension(file);
                    if (!extensions.contains(ext) && !extensions.contains("." + ext)) {
                        return FileVisitResult.CONTINUE;
                    }
                }

                // 检查是否匹配查询
                String fileName = file.getFileName().toString();
                if (!fileName.matches("(?i)" + pattern)) {
                    // 也尝试匹配完整路径
                    if (!file.toString().matches("(?i).*" + pattern + ".*")) {
                        return FileVisitResult.CONTINUE;
                    }
                }

                // 构建结果
                Map<String, Object> fileInfo = new HashMap<>();
                fileInfo.put("path", file.toString());
                fileInfo.put("name", fileName);
                fileInfo.put("size", attrs.size());
                fileInfo.put("lastModified", attrs.lastModifiedTime().toString());

                // 可选：包含文件内容
                if (includeContent && attrs.size() <= config.getMaxFileSizeBytes()) {
                    try {
                        String content = Files.readString(file);
                        // 限制内容长度
                        if (content.length() > 10000) {
                            content = content.substring(0, 10000) + "...(truncated)";
                        }
                        fileInfo.put("content", content);
                    } catch (Exception e) {
                        log.debug("Could not read file content: {}", file);
                    }
                }

                results.add(fileInfo);
                count.incrementAndGet();

                return FileVisitResult.CONTINUE;
            }

            @Override
            public FileVisitResult preVisitDirectory(Path dir, BasicFileAttributes attrs) {
                String dirName = dir.getFileName() != null ? dir.getFileName().toString() : "";

                // 跳过隐藏目录（如果配置不允许）
                if (!config.isIncludeHidden() && dirName.startsWith(".")) {
                    return FileVisitResult.SKIP_SUBTREE;
                }

                // 跳过排除的目录
                if (isExcluded(dir)) {
                    return FileVisitResult.SKIP_SUBTREE;
                }

                return FileVisitResult.CONTINUE;
            }

            @Override
            public FileVisitResult visitFileFailed(Path file, IOException exc) {
                log.debug("Failed to visit file: {}", file);
                return FileVisitResult.CONTINUE;
            }
        });

        return results;
    }

    private boolean isFileAllowed(Path file) {
        // 检查文件大小限制
        try {
            if (Files.size(file) > config.getMaxFileSizeBytes()) {
                return false;
            }
        } catch (IOException e) {
            return false;
        }

        return true;
    }

    private boolean isPathAllowed(String path) {
        if (config.getAllowedRoots() == null || config.getAllowedRoots().isEmpty()) {
            return true; // 如果没有配置限制，允许所有
        }

        Path inputPath = Paths.get(path).toAbsolutePath().normalize();

        for (String allowedRoot : config.getAllowedRoots()) {
            Path allowedPath = Paths.get(allowedRoot).toAbsolutePath().normalize();
            if (inputPath.startsWith(allowedPath)) {
                return true;
            }
        }

        return false;
    }

    private boolean isExcluded(Path dir) {
        if (config.getExcludedPatterns() == null) {
            return false;
        }

        String dirPath = dir.toString();
        for (String pattern : config.getExcludedPatterns()) {
            if (dirPath.matches(pattern)) {
                return true;
            }
        }

        return false;
    }

    private String getFileExtension(Path file) {
        String name = file.getFileName().toString();
        int lastDot = name.lastIndexOf('.');
        return lastDot > 0 ? name.substring(lastDot + 1) : "";
    }

    private String getDefaultRootDir() {
        if (config.getAllowedRoots() != null && !config.getAllowedRoots().isEmpty()) {
            return config.getAllowedRoots().get(0);
        }
        return System.getProperty("user.home");
    }

    // ==================== 工具方法 ====================

    private String extractString(Map<String, Object> map, String key, String defaultValue) {
        if (map == null || !map.containsKey(key)) {
            return defaultValue;
        }
        Object value = map.get(key);
        return value != null ? value.toString() : defaultValue;
    }

    private Integer extractInt(Map<String, Object> map, String key, int defaultValue) {
        if (map == null || !map.containsKey(key)) {
            return defaultValue;
        }
        Object value = map.get(key);
        if (value instanceof Number) {
            return ((Number) value).intValue();
        }
        try {
            return Integer.parseInt(value.toString());
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }

    private boolean extractBoolean(Map<String, Object> map, String key, boolean defaultValue) {
        if (map == null || !map.containsKey(key)) {
            return defaultValue;
        }
        Object value = map.get(key);
        if (value instanceof Boolean) {
            return (Boolean) value;
        }
        return Boolean.parseBoolean(value.toString());
    }

    private List<String> extractStringList(Map<String, Object> map, String key) {
        if (map == null || !map.containsKey(key)) {
            return Collections.emptyList();
        }
        Object value = map.get(key);
        if (value instanceof List) {
            return ((List<?>) value).stream()
                    .map(Object::toString)
                    .collect(Collectors.toList());
        }
        return Collections.emptyList();
    }
}
