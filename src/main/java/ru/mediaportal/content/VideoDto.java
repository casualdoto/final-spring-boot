package ru.mediaportal.content;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import ru.mediaportal.web.HttpUrl;

public final class VideoDto {
    private VideoDto() {
    }

    public record Request(
            @NotBlank @Size(max = 255) String title,
            @NotBlank @Size(max = 2048) @HttpUrl String url,
            @NotNull @Positive Integer durationSeconds) {
    }

    public record Response(long id, String title, String url, int durationSeconds) {
    }
}
