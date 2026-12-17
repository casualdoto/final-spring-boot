package ru.mediaportal.content;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.test.util.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PodcastServiceTest {
    @Mock PodcastRepository repository;
    @Mock ApplicationEventPublisher events;
    @InjectMocks PodcastService service;

    @Test
    void createsPodcastWithSortedEpisodes() {
        when(repository.save(any(Podcast.class))).thenAnswer(call -> {
            Podcast saved = call.getArgument(0);
            ReflectionTestUtils.setField(saved, "id", 1L);
            return saved;
        });

        PodcastDto.Response result = service.create(new PodcastDto.Request("Tech", List.of(episode(2), episode(1))));

        assertThat(result.id()).isEqualTo(1L);
        assertThat(result.episodes()).extracting(PodcastDto.EpisodeResponse::number).containsExactly(1, 2);
    }

    @Test
    void replacesExistingEpisodes() {
        Podcast existing = new Podcast("Old");
        ReflectionTestUtils.setField(existing, "id", 1L);
        existing.addEpisodes(List.of(episode(1), episode(2)));
        when(repository.findForUpdate(1L)).thenReturn(Optional.of(existing));

        PodcastDto.Response result = service.update(1L, new PodcastDto.Request("New", List.of(episode(2))));

        assertThat(result.title()).isEqualTo("New");
        assertThat(result.episodes()).extracting(PodcastDto.EpisodeResponse::number).containsExactly(2);
        verify(events).publishEvent(new ContentChanged(ContentType.PODCAST, 1L));
    }

    @Test
    void rejectsDuplicateEpisodeNumbersBeforeSaving() {
        var request = new PodcastDto.Request("Tech", List.of(episode(1), episode(1)));

        assertThatThrownBy(() -> service.create(request)).isInstanceOf(DuplicateEpisodeNumber.class);
        verifyNoInteractions(repository, events);
    }

    @Test
    void deletesExistingPodcastAndNotifiesCache() {
        Podcast podcast = new Podcast("Tech");
        when(repository.findForUpdate(3L)).thenReturn(Optional.of(podcast));

        service.delete(3L);

        verify(repository).delete(podcast);
        verify(events).publishEvent(new ContentChanged(ContentType.PODCAST, 3L));
    }

    @Test
    void reportsMissingPodcast() {
        when(repository.findById(42L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.get(42L)).isInstanceOf(ContentNotFound.class);
    }

    private PodcastDto.EpisodeRequest episode(int number) {
        return new PodcastDto.EpisodeRequest(number, "Episode " + number, "https://example.com/audio", 90);
    }
}
