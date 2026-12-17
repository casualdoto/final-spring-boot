package ru.mediaportal.redis;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ZSetOperations.TypedTuple;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Service;

import ru.mediaportal.content.ArticleService;
import ru.mediaportal.content.ContentType;
import ru.mediaportal.content.PodcastService;
import ru.mediaportal.content.VideoService;

@Service
public class PopularityService {
    private static final Logger log = LoggerFactory.getLogger(PopularityService.class);
    private static final int LIMIT = 10;
    private static final int PAGE_SIZE = 32;
    private static final RedisScript<Long> INCREMENT_WITH_EXPIRY = RedisScript.of("""
            redis.call('ZINCRBY', KEYS[1], 1, ARGV[1])
            return redis.call('EXPIREAT', KEYS[1], ARGV[2])
            """, Long.class);

    private final StringRedisTemplate redis;
    private final Clock clock;
    private final ArticleService articles;
    private final VideoService videos;
    private final PodcastService podcasts;

    public PopularityService(StringRedisTemplate redis, Clock clock, ArticleService articles,
                             VideoService videos, PodcastService podcasts) {
        this.redis = redis;
        this.clock = clock;
        this.articles = articles;
        this.videos = videos;
        this.podcasts = podcasts;
    }

    public void recordView(ContentType type, long id) {
        Instant hour = currentHour();
        String member = type.name() + ":" + id;
        long expiresAt = hour.plus(2, ChronoUnit.HOURS).getEpochSecond();
        try {
            redis.execute(INCREMENT_WITH_EXPIRY, List.of(key(hour)), member, Long.toString(expiresAt));
        } catch (DataAccessException ex) {
            log.warn("Cannot record a view for {}", member, ex);
        }
    }

    public List<PopularItem> top() {
        String key = key(currentHour());
        List<PopularItem> result = new ArrayList<>(LIMIT);
        for (long offset = 0; result.size() < LIMIT; offset += PAGE_SIZE) {
            Set<TypedTuple<String>> page = readPage(key, offset);
            for (TypedTuple<String> entry : page) {
                String[] member = entry.getValue().split(":", 2);
                ContentType type = ContentType.valueOf(member[0]);
                long id = Long.parseLong(member[1]);
                findTitle(type, id).ifPresent(title ->
                        result.add(new PopularItem(type, id, title, entry.getScore().longValue())));
                if (result.size() == LIMIT) {
                    return result;
                }
            }
            if (page.size() < PAGE_SIZE) {
                break;
            }
        }
        return result;
    }

    private Set<TypedTuple<String>> readPage(String key, long offset) {
        try {
            return redis.opsForZSet().reverseRangeWithScores(key, offset, offset + PAGE_SIZE - 1);
        } catch (DataAccessException ex) {
            log.warn("Cannot read the popularity ranking", ex);
            throw new PopularityUnavailable(ex);
        }
    }

    private Optional<String> findTitle(ContentType type, long id) {
        return switch (type) {
            case ARTICLE -> articles.findTitle(id);
            case VIDEO -> videos.findTitle(id);
            case PODCAST -> podcasts.findTitle(id);
        };
    }

    private Instant currentHour() {
        return clock.instant().truncatedTo(ChronoUnit.HOURS);
    }

    private static String key(Instant hour) {
        return "media:views:" + hour.getEpochSecond();
    }

    public record PopularItem(ContentType type, long id, String title, long views) {
    }
}
