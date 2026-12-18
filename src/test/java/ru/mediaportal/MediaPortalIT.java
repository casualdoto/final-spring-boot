package ru.mediaportal;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.Set;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.DockerClientFactory;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import ru.mediaportal.content.ArticleDto;
import ru.mediaportal.content.ArticleService;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
class MediaPortalIT {
    private static final String ARTICLE = """
            {"title":"Original","text":"Text","author":"Author","publicationDate":"2026-12-17"}
            """;
    private static final String VIDEO = """
            {"title":"Original","url":"https://example.com/video","durationSeconds":30}
            """;
    private static final String EPISODE = """
            {"number":%d,"title":"Episode","audioUrl":"https://example.com/audio","durationSeconds":60}
            """;
    private static final String PODCAST = """
            {"title":"Original","episodes":[%s,%s]}
            """.formatted(EPISODE.formatted(2), EPISODE.formatted(1));
    private static final String RANKING = "/api/content/popular";

    @Container
    static final PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:17-alpine");

    @Container
    static final GenericContainer<?> redisContainer = new GenericContainer<>("redis:7.4-alpine")
            .withExposedPorts(6379);

    @DynamicPropertySource
    static void connectContainers(DynamicPropertyRegistry properties) {
        properties.add("spring.datasource.url", postgres::getJdbcUrl);
        properties.add("spring.datasource.username", postgres::getUsername);
        properties.add("spring.datasource.password", postgres::getPassword);
        properties.add("spring.data.redis.host", redisContainer::getHost);
        properties.add("spring.data.redis.port", () -> redisContainer.getMappedPort(6379));
    }

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;
    @Autowired JdbcTemplate database;
    @Autowired StringRedisTemplate redis;
    @Autowired TestClock clock;
    @Autowired ArticleService articles;
    @Autowired TransactionTemplate transaction;

    @BeforeEach
    void resetRedisAndClock() {
        Set<String> keys = redis.keys("media:*");
        if (!keys.isEmpty()) {
            redis.delete(keys);
        }
        clock.set(Instant.now().truncatedTo(ChronoUnit.HOURS));
    }

    @ParameterizedTest
    @EnumSource(Resource.class)
    void fullCrudAndCacheEviction(Resource resource) throws Exception {
        long id = create(resource.path, resource.body);
        String url = resource.path + "/" + id;
        String cacheKey = "media:content:" + resource.path.substring("/api/".length()) + "::" + id;

        mvc.perform(get(resource.path))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id == " + id + ")].title", contains("Original")));
        mvc.perform(get(url)).andExpect(status().isOk()).andExpect(jsonPath("$.title").value("Original"));
        assertThat(redis.getExpire(cacheKey)).isBetween(1L, 300L);

        mvc.perform(put(url).contentType(APPLICATION_JSON).content(resource.body.replace("Original", "Updated")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.title").value("Updated"));
        assertThat(redis.hasKey(cacheKey)).isFalse();
        mvc.perform(get(url)).andExpect(status().isOk()).andExpect(jsonPath("$.title").value("Updated"));
        mvc.perform(delete(url)).andExpect(status().isNoContent());
        assertThat(redis.hasKey(cacheKey)).isFalse();
        mvc.perform(get(url)).andExpect(status().isNotFound()).andExpect(jsonPath("$.status").value(404));
        mvc.perform(put(url).contentType(APPLICATION_JSON).content(resource.body)).andExpect(status().isNotFound());
        mvc.perform(delete(url)).andExpect(status().isNotFound());
    }

    @Test
    void replacesEpisodesAtomicallyAndDeletesThemWithPodcast() throws Exception {
        long id = create(Resource.PODCAST.path, PODCAST);
        String url = Resource.PODCAST.path + "/" + id;
        mvc.perform(get(url)).andExpect(jsonPath("$.episodes[*].number", contains(1, 2)));

        mvc.perform(put(url).contentType(APPLICATION_JSON)
                        .content(PODCAST.replace("\"number\":2", "\"number\":1")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.violations[0].field").value("episodes"));
        assertThat(episodeCount(id)).isEqualTo(2L);
        mvc.perform(get(url)).andExpect(jsonPath("$.episodes[*].number", contains(1, 2)));

        mvc.perform(put(url).contentType(APPLICATION_JSON).content("""
                {"title":"New title","episodes":[%s]}
                """.formatted(EPISODE.formatted(2).replace("Episode", "Changed"))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.episodes[0].title").value("Changed"));
        assertThat(episodeCount(id)).isEqualTo(1L);
        mvc.perform(delete(url)).andExpect(status().isNoContent());
        assertThat(episodeCount(id)).isZero();

        long emptyId = create(Resource.PODCAST.path, """
                {"title":"Empty podcast","episodes":[]}
                """);
        mvc.perform(get(Resource.PODCAST.path + "/" + emptyId))
                .andExpect(status().isOk()).andExpect(jsonPath("$.episodes").isEmpty());
    }

    @Test
    void usesConsistentErrorsForInvalidInput() throws Exception {
        mvc.perform(post(Resource.ARTICLE.path).contentType(APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.violations", hasSize(4)));
        mvc.perform(post(Resource.VIDEO.path).contentType(APPLICATION_JSON)
                        .content(VIDEO.replace("https://example.com/video", "file:///video").replace(":30", ":0")))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.violations", hasSize(2)));
        mvc.perform(post(Resource.VIDEO.path).contentType(APPLICATION_JSON).content(VIDEO.replace(":30", ":0.5")))
                .andExpect(status().isBadRequest());
        mvc.perform(post(Resource.PODCAST.path).contentType(APPLICATION_JSON)
                        .content(PODCAST.replace("https://example.com/audio", "relative/path")))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.violations", hasSize(2)));
        mvc.perform(post(Resource.ARTICLE.path).contentType(APPLICATION_JSON).content("{"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.message", notNullValue()));
        mvc.perform(get(Resource.VIDEO.path + "/-1"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void countsCachedViewsSeparatelyByTypeAndResetsAtTheNextUtcHour() throws Exception {
        long id = 400_000;
        database.update("insert into articles values (?, 'Article', 'Text', 'Author', date '2026-12-17')", id);
        database.update("insert into videos values (?, 'Video', 'https://example.com/video', 30)", id);
        redis.opsForValue().set("media:content:articles::" + id, """
                {"id":400000,"title":"Cached article","text":"Text","author":"Author","publicationDate":"2026-12-17"}
                """);
        mvc.perform(get(Resource.ARTICLE.path + "/" + id))
                .andExpect(status().isOk()).andExpect(jsonPath("$.title").value("Cached article"));
        mvc.perform(get(Resource.ARTICLE.path + "/" + id)).andExpect(status().isOk());
        mvc.perform(get(Resource.VIDEO.path + "/" + id)).andExpect(status().isOk());
        mvc.perform(get(RANKING))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].type", contains("ARTICLE", "VIDEO")))
                .andExpect(jsonPath("$[*].id", contains((int) id, (int) id)))
                .andExpect(jsonPath("$[*].views", contains(2, 1)))
                .andExpect(jsonPath("$[0].title").value("Article"));
        mvc.perform(get(RANKING)).andExpect(jsonPath("$[0].views").value(2));
        assertThat(redis.getExpire(viewKey())).isBetween(3500L, 7200L);
        clock.set(clock.instant().plus(1, ChronoUnit.HOURS));
        mvc.perform(get(RANKING)).andExpect(jsonPath("$").isEmpty());
        mvc.perform(get(Resource.ARTICLE.path + "/" + id)).andExpect(status().isOk());
        mvc.perform(get(RANKING)).andExpect(jsonPath("$[0].views").value(1));
    }

    @Test
    void fillsTenSlotsAfterSkippingDeletedContent() throws Exception {
        long deleted = create(Resource.VIDEO.path, VIDEO);
        mvc.perform(get(Resource.VIDEO.path + "/" + deleted)).andExpect(status().isOk());
        mvc.perform(delete(Resource.VIDEO.path + "/" + deleted)).andExpect(status().isNoContent());
        redis.opsForZSet().incrementScore(viewKey(), "VIDEO:" + deleted, 100);
        for (int i = 0; i < 32; i++) {
            redis.opsForZSet().add(viewKey(), "VIDEO:" + (900_000 + i), 100);
        }
        for (int i = 0; i < 11; i++) {
            long id = create(Resource.VIDEO.path, VIDEO);
            redis.opsForZSet().add(viewKey(), "VIDEO:" + id, i + 1);
        }
        mvc.perform(get(RANKING))
                .andExpect(jsonPath("$", hasSize(10)))
                .andExpect(jsonPath("$[0].views").value(11))
                .andExpect(jsonPath("$[9].views").value(2));
    }

    @Test
    void rollbackKeepsCachedEntryAndDatabaseState() throws Exception {
        long id = create(Resource.ARTICLE.path, ARTICLE);
        String url = Resource.ARTICLE.path + "/" + id;
        mvc.perform(get(url)).andExpect(status().isOk());
        ArticleDto.Request update = mapper.readValue(ARTICLE.replace("Original", "Rolled back"), ArticleDto.Request.class);
        transaction.executeWithoutResult(status -> {
            articles.update(id, update);
            status.setRollbackOnly();
        });

        assertThat(redis.hasKey("media:content:articles::" + id)).isTrue();
        assertThat(articles.get(id).title()).isEqualTo("Original");
    }

    @Test
    void crudFallsBackToPostgresWhenRedisIsUnreachable() throws Exception {
        var docker = DockerClientFactory.instance().client();
        String containerId = redisContainer.getContainerId();
        docker.pauseContainerCmd(containerId).exec();
        try {
            long id = create(Resource.VIDEO.path, VIDEO);
            String url = Resource.VIDEO.path + "/" + id;
            mvc.perform(get(url)).andExpect(status().isOk()).andExpect(jsonPath("$.title").value("Original"));
            mvc.perform(put(url).contentType(APPLICATION_JSON).content(VIDEO.replace("Original", "Updated")))
                    .andExpect(status().isOk());
            mvc.perform(delete(url)).andExpect(status().isNoContent());
            mvc.perform(get(RANKING)).andExpect(status().isServiceUnavailable())
                    .andExpect(jsonPath("$.status").value(503));
        } finally {
            docker.unpauseContainerCmd(containerId).exec();
        }
    }

    @Test
    void documentsTheApiAndErrors() throws Exception {
        mvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/api/articles'].post.responses['201']", notNullValue()))
                .andExpect(jsonPath("$.paths['/api/podcasts/{id}'].delete.responses['204']", notNullValue()))
                .andExpect(jsonPath("$.paths['/api/content/popular'].get.responses['503']", notNullValue()))
                .andExpect(jsonPath("$.components.schemas.ApiError.properties.violations.items['$ref']")
                        .value("#/components/schemas/Violation"))
                .andExpect(jsonPath("$.components.schemas.Violation.properties.field", notNullValue()));
    }

    private long create(String path, String body) throws Exception {
        var response = mvc.perform(post(path).contentType(APPLICATION_JSON).content(body))
                .andExpect(status().isCreated())
                .andReturn().getResponse();
        long id = mapper.readTree(response.getContentAsString()).get("id").asLong();
        assertThat(response.getHeader("Location")).isEqualTo(path + "/" + id);
        return id;
    }

    private long episodeCount(long id) {
        return database.queryForObject("select count(*) from podcast_episodes where podcast_id = ?", Long.class, id);
    }

    private String viewKey() {
        return "media:views:" + clock.instant().truncatedTo(ChronoUnit.HOURS).getEpochSecond();
    }

    enum Resource {
        ARTICLE("/api/articles", MediaPortalIT.ARTICLE),
        VIDEO("/api/videos", MediaPortalIT.VIDEO),
        PODCAST("/api/podcasts", MediaPortalIT.PODCAST);

        final String path;
        final String body;

        Resource(String path, String body) {
            this.path = path;
            this.body = body;
        }
    }

    @TestConfiguration
    static class ClockConfig {
        @Bean
        @Primary
        TestClock testClock() {
            return new TestClock();
        }
    }

    static class TestClock extends Clock {
        private Instant instant = Instant.now();

        void set(Instant instant) {
            this.instant = instant;
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return Clock.fixed(instant, zone);
        }

        @Override
        public Instant instant() {
            return instant;
        }
    }
}
