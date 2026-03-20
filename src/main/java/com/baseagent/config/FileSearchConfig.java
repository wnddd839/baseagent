package com.baseagent.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

import java.util.ArrayList;
import java.util.List;

/**
 * 文件搜索配置
 */
@Data
@Configuration
@ConfigurationProperties(prefix = "agent.file-search")
public class FileSearchConfig {

    /**
     * 是否启用文件搜索功能
     */
    private boolean enabled = true;

    /**
     * 允许搜索的根目录列表
     */
    private List<String> allowedRoots = new ArrayList<>();

    /**
     * 禁止搜索的目录模式
     */
    private List<String> excludedPatterns = new ArrayList<>();

    /**
     * 最大搜索结果数
     */
    private int maxResults = 100;

    /**
     * 最大文件大小（字节），超过此大小不读取内容
     */
    private long maxFileSizeBytes = 1024 * 1024; // 1MB

    /**
     * 搜索超时时间（秒）
     */
    private int timeoutSeconds = 30;

    /**
     * 是否允许搜索隐藏文件
     */
    private boolean includeHidden = false;

    /**
     * 默认文件扩展名过滤器
     */
    private List<String> defaultExtensions = new ArrayList<>();
}
