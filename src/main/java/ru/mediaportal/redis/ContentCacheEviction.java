package ru.mediaportal.redis;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

import ru.mediaportal.content.ContentChanged;

import static ru.mediaportal.redis.RedisCacheConfig.ARTICLES;
import static ru.mediaportal.redis.RedisCacheConfig.PODCASTS;
import static ru.mediaportal.redis.RedisCacheConfig.VIDEOS;

@Component
public class ContentCacheEviction {
    private static final Logger log = LoggerFactory.getLogger(ContentCacheEviction.class);

    private final CacheManager cacheManager;

    public ContentCacheEviction(CacheManager cacheManager) {
        this.cacheManager = cacheManager;
    }

    @TransactionalEventListener
    public void evict(ContentChanged change) {
        String name = switch (change.type()) {
            case ARTICLE -> ARTICLES;
            case VIDEO -> VIDEOS;
            case PODCAST -> PODCASTS;
        };
        Cache cache = cacheManager.getCache(name);
        try {
            cache.evict(change.id());
        } catch (RuntimeException ex) {
            log.warn("Cannot evict Redis cache {} for {}", name, change.id(), ex);
        }
    }
}
