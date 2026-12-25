package com.example.emb.service.common;

import com.example.emb.config.RedisConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.stereotype.Component;

/**
 * Explicit cache eviction for write paths that cannot use {@code @CacheEvict}.
 *
 * <p>Several controllers write MyBatis mappers directly from {@code private} handler methods. Putting
 * cache annotations on those controllers would make Spring proxy them, and private handlers would then
 * run against the proxy instance (with null injected fields). They call this component instead.</p>
 */
@Component
public class CacheInvalidator {

    private static final Logger log = LoggerFactory.getLogger(CacheInvalidator.class);

    private final CacheManager cacheManager;

    public CacheInvalidator(CacheManager cacheManager) {
        this.cacheManager = cacheManager;
    }

    public void evictEquipment() {
        clear(RedisConfig.CACHE_EQUIPMENT);
    }

    public void evictGreatWorks() {
        clear(RedisConfig.CACHE_GREAT_WORKS);
    }

    private void clear(String cacheName) {
        try {
            Cache cache = cacheManager.getCache(cacheName);
            if (cache != null) {
                cache.clear();
            }
        } catch (RuntimeException e) {
            // Never fail a write because Redis is unavailable; the cache TTL bounds any staleness.
            log.warn("Could not clear cache [{}]: {}", cacheName, e.getMessage());
        }
    }
}
