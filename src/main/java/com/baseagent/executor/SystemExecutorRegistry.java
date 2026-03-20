package com.baseagent.executor;

import com.baseagent.model.SystemManifest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * System 执行器注册中心
 * 管理所有 system 执行器
 */
@Component
@Slf4j
public class SystemExecutorRegistry {

    /**
     * 执行器映射：systemId -> 执行器列表
     */
    private final Map<String, List<SystemExecutor>> executors = new ConcurrentHashMap<>();

    /**
     * 所有执行器列表
     */
    private final List<SystemExecutor> allExecutors = new ArrayList<>();

    /**
     * 注册执行器
     * @param executor 执行器
     */
    public void register(SystemExecutor executor) {
        if (executor == null) {
            throw new IllegalArgumentException("Executor cannot be null");
        }

        SystemManifest manifest = executor.getManifest();
        if (manifest == null || manifest.getId() == null) {
            throw new IllegalArgumentException("Executor must have a valid manifest with ID");
        }

        String systemId = manifest.getId();
        executors.computeIfAbsent(systemId, k -> new ArrayList<>()).add(executor);
        allExecutors.add(executor);

        // 按优先级排序
        executors.get(systemId).sort(Comparator.comparingInt(SystemExecutor::getPriority));

        log.info("Registered executor for system: {} (priority: {})",
                systemId, executor.getPriority());
    }

    /**
     * 获取支持指定 system 的执行器
     * @param systemId system 标识
     * @return 执行器列表
     */
    public List<SystemExecutor> getExecutors(String systemId) {
        if (systemId == null) {
            return Collections.emptyList();
        }
        return executors.getOrDefault(systemId, Collections.emptyList());
    }

    /**
     * 获取支持指定 system 的最佳执行器
     * @param systemId system 标识
     * @return 最佳执行器，如果没有则返回 null
     */
    public SystemExecutor getBestExecutor(String systemId) {
        if (systemId == null) {
            return null;
        }
        List<SystemExecutor> executors = getExecutors(systemId);
        return executors.isEmpty() ? null : executors.get(0);
    }

    /**
     * 获取所有执行器
     * @return 所有执行器
     */
    public List<SystemExecutor> getAllExecutors() {
        return Collections.unmodifiableList(allExecutors);
    }

    /**
     * 移除执行器
     * @param executor 执行器
     */
    public void unregister(SystemExecutor executor) {
        if (executor == null || executor.getManifest() == null) {
            return;
        }

        String systemId = executor.getManifest().getId();
        if (systemId == null) {
            return;
        }

        List<SystemExecutor> executorList = executors.get(systemId);
        if (executorList != null) {
            executorList.remove(executor);
            if (executorList.isEmpty()) {
                executors.remove(systemId);
            }
        }
        allExecutors.remove(executor);

        log.info("Unregistered executor for system: {}", systemId);
    }

    /**
     * 检查是否有支持指定 system 的执行器
     * @param systemId system 标识
     * @return 是否有支持的执行器
     */
    public boolean hasExecutor(String systemId) {
        if (systemId == null) {
            return false;
        }
        return !getExecutors(systemId).isEmpty();
    }

    /**
     * 获取支持的 system 列表
     * @return 支持的 system 列表
     */
    public Set<String> getSupportedSystems() {
        return Collections.unmodifiableSet(executors.keySet());
    }
}
