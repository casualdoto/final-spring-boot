package ru.mediaportal.content;

import jakarta.persistence.*;

@Entity
@Table(name = "podcast_episodes")
public class PodcastEpisode {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "podcast_id")
    private Podcast podcast;

    private int number;
    private String title;
    private String audioUrl;
    private int durationSeconds;

    protected PodcastEpisode() {
    }

    PodcastEpisode(Podcast podcast, PodcastDto.EpisodeRequest request) {
        this.podcast = podcast;
        this.number = request.number();
        this.title = request.title();
        this.audioUrl = request.audioUrl();
        this.durationSeconds = request.durationSeconds();
    }

    PodcastDto.EpisodeResponse toResponse() {
        return new PodcastDto.EpisodeResponse(number, title, audioUrl, durationSeconds);
    }
}
