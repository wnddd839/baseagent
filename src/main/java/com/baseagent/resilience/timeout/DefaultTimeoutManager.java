package com.baseagent.resilience.timeout;

import lombok.extern.slf4j.Slf4j;

import java.util.concurrent.*;

/**
 * 默认超时管理器实现
 * 使用 ExecutorService 实现超时控制
 */
@Slf4j
public class DefaultTimeoutManager implements TimeoutManager {

    /**
     * 默认超时时间（毫秒）
     */
    public static final long DEFAULT_TIMEOUT_MS = 30000L;

    private final String systemId;
    private volatile long timeoutMs;
    private final ExecutorService executorService;

    /**
     * 使用默认配置创建
     * @param systemId 系统ID
     */
    public DefaultTimeoutManager(String systemId) {
        this(systemId, DEFAULT_TIMEOUT_MS);
    }

    /**
     * 使用自定义超时时间创建
     * @param systemId 系统ID
     * @param timeoutMs 超时时间（毫秒）
     */
    public DefaultTimeoutManager(String systemId, long timeoutMs) {
        this.systemId = systemId;
        this.timeoutMs = timeoutMs;
        this.executorService = Executors.newCachedThreadPool(r -> {
            Thread thread = new Thread(r, "timeout-manager-" + systemId);
            thread.setDaemon(true);
            return thread;
        });
    }

    @Override
    public <T> T executeWithTimeout(Callable<T> task, long timeoutMs) throws TimeoutException, Exception {
        if (timeoutMs <= 0) {
            timeoutMs = this.timeoutMs;
        }

        Future<T> future = executorService.submit(task);

        try {
            return future.get(timeoutMs, TimeUnit.MILLISECONDS);
        } catch (TimeoutException e) {
            log.warn("Task timed out after {}ms for system [{}]", timeoutMs, systemId);
            future.cancel(true);
            throw new TimeoutException("Task timed out after " + timeoutMs + "ms");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            future.cancel(true);
            throw e;
        } catch (ExecutionException e) {
            Throwable cause = e.getCause();
            if (cause instanceof Exception) {
                throw (Exception) cause;
            }
            throw new RuntimeException(cause);
        }
    }

    @Override
    public void setTimeout(long timeoutMs) {
        if (timeoutMs <= 0) {
            throw new IllegalArgumentException("Timeout must be positive");
        }
        this.timeoutMs = timeoutMs;
        log.debug("Timeout for system [{}] set to {}ms", systemId, timeoutMs);
    }

    @Override
    public long getTimeout() {
        return timeoutMs;
    }

    @Override
    public String getSystemId() {
        return systemId;
    }

    /**
     * 关闭超时管理器
     */
    public void shutdown() {
        executorService.shutdown();
        try {
            if (!executorService.awaitTermination(5, TimeUnit.SECONDS)) {
                executorService.shutdownNow();
            }
        } catch (InterruptedException e) {
            executorService.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }

    /**
     * Builder 构建器
     */
    public static Builder builder(String systemId) {
        return new Builder(systemId);
    }

    public static class Builder {
        private final String systemId;
        private long timeoutMs = DEFAULT_TIMEOUT_MS;

        public Builder(String systemId) {
            this.systemId = systemId;
        }

        public Builder timeoutMs(long timeoutMs) {
            this.timeoutMs = timeoutMs;
            return this;
        }

        public DefaultTimeoutManager build() {
            return new DefaultTimeoutManager(systemId, timeoutMs);
        }
    }
}
