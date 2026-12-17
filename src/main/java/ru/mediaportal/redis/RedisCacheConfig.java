package ru.mediaportal.redis;

import java.time.Duration;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cache.Cache;
import org.springframework.cache.annotation.CachingConfigurer;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cache.interceptor.CacheErrorHandler;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.cache.RedisCacheConfiguration;
import org.springframework.data.redis.cache.RedisCacheManager;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.serializer.Jackson2JsonRedisSerializer;
import org.springframework.data.redis.serializer.RedisSerializationContext.SerializationPair;

import ru.mediaportal.content.ArticleDto;
import ru.mediaportal.content.PodcastDto;
import ru.mediaportal.content.VideoDto;

@Configuration
@EnableCaching
public class RedisCacheConfig implements CachingConfigurer {
    static final String ARTICLES = "articles";
    static final String VIDEOS = "videos";
    static final String PODCASTS = "podcasts";

    private static final Logger log = LoggerFactory.getLogger(RedisCacheConfig.class);

    @Bean
    RedisCacheManager redisCacheManager(RedisConnectionFactory connectionFactory, ObjectMapper mapper) {
        return RedisCacheManager.builder(connectionFactory)
                .withCacheConfiguration(ARTICLES, configuration(mapper, ArticleDto.Response.class))
                .withCacheConfiguration(VIDEOS, configuration(mapper, VideoDto.Response.class))
                .withCacheConfiguration(PODCASTS, configuration(mapper, PodcastDto.Response.class))
                .disableCreateOnMissingCache()
                .build();
    }

    private RedisCacheConfiguration configuration(ObjectMapper mapper, Class<?> responseType) {
        return RedisCacheConfiguration.defaultCacheConfig()
                .prefixCacheNameWith("media:content:")
                .entryTtl(Duration.ofMinutes(5))
                .disableCachingNullValues()
                .serializeValuesWith(SerializationPair.fromSerializer(
                        new Jackson2JsonRedisSerializer<>(mapper, responseType)));
    }

    @Override
    public CacheErrorHandler errorHandler() {
        return new CacheErrorHandler() {
            @Override
            public void handleCacheGetError(RuntimeException ex, Cache cache, Object key) {
                log.warn("Cannot read Redis cache {} for {}", cache.getName(), key, ex);
            }

            @Override
            public void handleCachePutError(RuntimeException ex, Cache cache, Object key, Object value) {
                log.warn("Cannot write Redis cache {} for {}", cache.getName(), key, ex);
            }

            @Override
            public void handleCacheEvictError(RuntimeException ex, Cache cache, Object key) {
                log.warn("Cannot evict Redis cache {} for {}", cache.getName(), key, ex);
            }

            @Override
            public void handleCacheClearError(RuntimeException ex, Cache cache) {
                log.warn("Cannot clear Redis cache {}", cache.getName(), ex);
            }
        };
    }
}
