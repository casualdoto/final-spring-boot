package ru.mediaportal.content;

import jakarta.persistence.*;

@Entity
@Table(name = "videos")
public class Video {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String title;
    private String url;
    private int durationSeconds;

    protected Video() {
    }

    Video(VideoDto.Request request) {
        update(request);
    }

    void update(VideoDto.Request request) {
        title = request.title();
        url = request.url();
        durationSeconds = request.durationSeconds();
    }

    String title() {
        return title;
    }

    VideoDto.Response toResponse() {
        return new VideoDto.Response(id, title, url, durationSeconds);
    }
}
