package com.baseagent.selector.impl;

import com.baseagent.model.SystemManifest;
import com.baseagent.selector.SystemSelector;
import com.baseagent.selector.dto.SelectorRequest;
import com.baseagent.selector.dto.SelectorResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Caching wrapper for system selector
 */
@Component
@Slf4j
public class CachingSystemSelector implements SystemSelector {

    private final SystemSelector delegate;

    @Autowired
    public CachingSystemSelector(@Qualifier("ruleBasedSystemSelector") SystemSelector delegate) {
        this.delegate = delegate;
    }

    @Value("${selector.cache-ttl-minutes:5}")
    private int cacheTtlMinutes;

    private final Map<String, CacheEntry> cache = new ConcurrentHashMap<>();

    @Override
    public SelectorResponse select(SelectorRequest request) {
        // Generate cache key
        String cacheKey = generateCacheKey(request);

        // Check cache
        CacheEntry cached = cache.get(cacheKey);
        if (cached != null && !cached.isExpired()) {
            log.debug("Cache hit for key: {}", cacheKey);
            return cached.response;
        }

        // Delegate to wrapped selector
        SelectorResponse response = delegate.select(request);

        // Cache the response
        if (response != null) {
            cache.put(cacheKey, new CacheEntry(response, cacheTtlMinutes));
            log.debug("Cached response for key: {}", cacheKey);
        }

        return response;
    }

    @Override
    public List<SystemManifest> preFilter(List<SystemManifest> systems, SelectorRequest request) {
        return delegate.preFilter(systems, request);
    }

    @Override
    public boolean supportsSemantic() {
        return delegate.supportsSemantic();
    }

    @Override
    public int getPriority() {
        return delegate.getPriority();
    }

    private String generateCacheKey(SelectorRequest request) {
        // Simple cache key based on user input
        // In production, might want to include system IDs and other filters
        return "selector:" + request.getUserInput().hashCode();
    }

    /**
     * Clear the cache
     */
    public void clearCache() {
        cache.clear();
        log.info("Selector cache cleared");
    }

    /**
     * Get cache size
     */
    public int getCacheSize() {
        return cache.size();
    }

    /**
     * Remove expired entries
     */
    public void evictExpired() {
        cache.entrySet().removeIf(entry -> entry.getValue().isExpired());
    }

    /**
     * Cache entry with TTL
     */
    private static class CacheEntry {
        final SelectorResponse response;
        final long timestamp;

        CacheEntry(SelectorResponse response, int ttlMinutes) {
            this.response = response;
            this.timestamp = System.currentTimeMillis() + (ttlMinutes * 60 * 1000L);
        }

        boolean isExpired() {
            return System.currentTimeMillis() > timestamp;
        }
    }
}
