package ru.mediaportal.web;

import java.net.URI;
import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import io.swagger.v3.oas.annotations.Operation;
import ru.mediaportal.content.ArticleDto;
import ru.mediaportal.content.ArticleService;
import ru.mediaportal.content.ContentType;
import ru.mediaportal.redis.CachedContent;
import ru.mediaportal.redis.PopularityService;

@RestController
@RequestMapping("/api/articles")
public class ArticleController {
    private final ArticleService service;
    private final CachedContent cache;
    private final PopularityService popularity;

    public ArticleController(ArticleService service, CachedContent cache, PopularityService popularity) {
        this.service = service;
        this.cache = cache;
        this.popularity = popularity;
    }

    @GetMapping
    @Operation(summary = "List articles")
    public List<ArticleDto.Response> list() {
        return service.list();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Create an article")
    public ResponseEntity<ArticleDto.Response> create(@Valid @RequestBody ArticleDto.Request request) {
        ArticleDto.Response response = service.create(request);
        return ResponseEntity.created(URI.create("/api/articles/" + response.id())).body(response);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Read an article and record a view")
    public ArticleDto.Response get(@Positive @PathVariable long id) {
        ArticleDto.Response response = cache.article(id);
        popularity.recordView(ContentType.ARTICLE, id);
        return response;
    }

    @PutMapping("/{id}")
    @Operation(summary = "Replace an article")
    public ArticleDto.Response update(@Positive @PathVariable long id, @Valid @RequestBody ArticleDto.Request request) {
        return service.update(id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Delete an article")
    public void delete(@Positive @PathVariable long id) {
        service.delete(id);
    }
}
