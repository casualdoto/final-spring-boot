package ru.mediaportal.web;

import java.net.URI;
import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import io.swagger.v3.oas.annotations.Operation;
import ru.mediaportal.content.PodcastDto;
import ru.mediaportal.content.PodcastService;
import ru.mediaportal.content.ContentType;
import ru.mediaportal.redis.CachedContent;
import ru.mediaportal.redis.PopularityService;

@RestController
@RequestMapping("/api/podcasts")
public class PodcastController {
    private final PodcastService service;
    private final CachedContent cache;
    private final PopularityService popularity;

    public PodcastController(PodcastService service, CachedContent cache, PopularityService popularity) {
        this.service = service;
        this.cache = cache;
        this.popularity = popularity;
    }

    @GetMapping
    @Operation(summary = "List podcasts")
    public List<PodcastDto.Response> list() {
        return service.list();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Create a podcast")
    public ResponseEntity<PodcastDto.Response> create(@Valid @RequestBody PodcastDto.Request request) {
        PodcastDto.Response response = service.create(request);
        return ResponseEntity.created(URI.create("/api/podcasts/" + response.id())).body(response);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Read a podcast and record a view")
    public PodcastDto.Response get(@Positive @PathVariable long id) {
        PodcastDto.Response response = cache.podcast(id);
        popularity.recordView(ContentType.PODCAST, id);
        return response;
    }

    @PutMapping("/{id}")
    @Operation(summary = "Replace a podcast")
    public PodcastDto.Response update(@Positive @PathVariable long id, @Valid @RequestBody PodcastDto.Request request) {
        return service.update(id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Delete a podcast")
    public void delete(@Positive @PathVariable long id) {
        service.delete(id);
    }
}
