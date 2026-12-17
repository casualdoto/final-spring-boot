package ru.mediaportal.web;

import java.net.URI;
import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import io.swagger.v3.oas.annotations.Operation;
import ru.mediaportal.content.VideoDto;
import ru.mediaportal.content.VideoService;
import ru.mediaportal.content.ContentType;
import ru.mediaportal.redis.CachedContent;
import ru.mediaportal.redis.PopularityService;

@RestController
@RequestMapping("/api/videos")
public class VideoController {
    private final VideoService service;
    private final CachedContent cache;
    private final PopularityService popularity;

    public VideoController(VideoService service, CachedContent cache, PopularityService popularity) {
        this.service = service;
        this.cache = cache;
        this.popularity = popularity;
    }

    @GetMapping
    @Operation(summary = "List videos")
    public List<VideoDto.Response> list() {
        return service.list();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Create a video")
    public ResponseEntity<VideoDto.Response> create(@Valid @RequestBody VideoDto.Request request) {
        VideoDto.Response response = service.create(request);
        return ResponseEntity.created(URI.create("/api/videos/" + response.id())).body(response);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Read a video and record a view")
    public VideoDto.Response get(@Positive @PathVariable long id) {
        VideoDto.Response response = cache.video(id);
        popularity.recordView(ContentType.VIDEO, id);
        return response;
    }

    @PutMapping("/{id}")
    @Operation(summary = "Replace a video")
    public VideoDto.Response update(@Positive @PathVariable long id, @Valid @RequestBody VideoDto.Request request) {
        return service.update(id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Delete a video")
    public void delete(@Positive @PathVariable long id) {
        service.delete(id);
    }
}
