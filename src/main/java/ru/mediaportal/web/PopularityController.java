package ru.mediaportal.web;

import java.util.List;

import io.swagger.v3.oas.annotations.Operation;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import ru.mediaportal.redis.PopularityService;

@RestController
public class PopularityController {
    private final PopularityService popularity;

    public PopularityController(PopularityService popularity) {
        this.popularity = popularity;
    }

    @GetMapping("/api/content/popular")
    @Operation(summary = "Get the ten most viewed items in the current UTC hour")
    public List<PopularityService.PopularItem> top() {
        return popularity.top();
    }
}
