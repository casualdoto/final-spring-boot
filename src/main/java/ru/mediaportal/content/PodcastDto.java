package ru.mediaportal.content;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import ru.mediaportal.web.HttpUrl;

public final class PodcastDto {
    private PodcastDto() {
    }

    public record Request(
            @NotBlank @Size(max = 255) String title,
            @NotNull List<@NotNull @Valid EpisodeRequest> episodes) {
    }

    public record EpisodeRequest(
            @NotNull @Positive Integer number,
            @NotBlank @Size(max = 255) String title,
            @NotBlank @Size(max = 2048) @HttpUrl String audioUrl,
            @NotNull @Positive Integer durationSeconds) {
    }

    public record Response(long id, String title, List<EpisodeResponse> episodes) {
    }

    public record EpisodeResponse(int number, String title, String audioUrl, int durationSeconds) {
    }
}
