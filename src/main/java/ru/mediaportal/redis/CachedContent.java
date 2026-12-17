package ru.mediaportal.redis;

import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;

import ru.mediaportal.content.ArticleDto;
import ru.mediaportal.content.ArticleService;
import ru.mediaportal.content.PodcastDto;
import ru.mediaportal.content.PodcastService;
import ru.mediaportal.content.VideoDto;
import ru.mediaportal.content.VideoService;

import static ru.mediaportal.redis.RedisCacheConfig.*;

@Service
public class CachedContent {
    private final ArticleService articles;
    private final VideoService videos;
    private final PodcastService podcasts;

    public CachedContent(ArticleService articles, VideoService videos, PodcastService podcasts) {
        this.articles = articles;
        this.videos = videos;
        this.podcasts = podcasts;
    }

    @Cacheable(ARTICLES)
    public ArticleDto.Response article(long id) {
        return articles.get(id);
    }

    @Cacheable(VIDEOS)
    public VideoDto.Response video(long id) {
        return videos.get(id);
    }

    @Cacheable(PODCASTS)
    public PodcastDto.Response podcast(long id) {
        return podcasts.get(id);
    }
}
