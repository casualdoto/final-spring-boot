package ru.mediaportal.content;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import jakarta.persistence.*;

@Entity
@Table(name = "podcasts")
public class Podcast {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String title;

    @OneToMany(mappedBy = "podcast", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<PodcastEpisode> episodes = new ArrayList<>();

    protected Podcast() {
    }

    Podcast(String title) {
        this.title = title;
    }

    void rename(String title) {
        this.title = title;
    }

    void removeEpisodes() {
        episodes.clear();
    }

    void addEpisodes(List<PodcastDto.EpisodeRequest> requests) {
        for (PodcastDto.EpisodeRequest request : requests) {
            episodes.add(new PodcastEpisode(this, request));
        }
    }

    String title() {
        return title;
    }

    PodcastDto.Response toResponse() {
        return new PodcastDto.Response(id, title, episodes.stream()
                .map(PodcastEpisode::toResponse)
                .sorted(Comparator.comparingInt(PodcastDto.EpisodeResponse::number))
                .toList());
    }
}
