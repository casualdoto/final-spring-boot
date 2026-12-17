package ru.mediaportal.content;

import java.util.List;
import java.util.Optional;
import java.util.HashSet;
import java.util.Set;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class PodcastService {
    private final PodcastRepository repository;
    private final ApplicationEventPublisher events;

    public PodcastService(PodcastRepository repository, ApplicationEventPublisher events) {
        this.repository = repository;
        this.events = events;
    }

    public List<PodcastDto.Response> list() {
        return repository.findAll(Sort.by("id")).stream().map(Podcast::toResponse).toList();
    }

    public PodcastDto.Response get(long id) {
        return find(id).toResponse();
    }

    public Optional<String> findTitle(long id) {
        return repository.findById(id).map(Podcast::title);
    }

    @Transactional
    public PodcastDto.Response create(PodcastDto.Request request) {
        validateEpisodeNumbers(request.episodes());
        Podcast podcast = new Podcast(request.title());
        podcast.addEpisodes(request.episodes());
        return repository.save(podcast).toResponse();
    }

    @Transactional
    public PodcastDto.Response update(long id, PodcastDto.Request request) {
        Podcast content = findForUpdate(id);
        validateEpisodeNumbers(request.episodes());
        content.rename(request.title());
        content.removeEpisodes();
        // Delete the existing rows before inserting replacements with the same episode numbers.
        repository.flush();
        content.addEpisodes(request.episodes());
        events.publishEvent(new ContentChanged(ContentType.PODCAST, id));
        return content.toResponse();
    }

    @Transactional
    public void delete(long id) {
        repository.delete(findForUpdate(id));
        events.publishEvent(new ContentChanged(ContentType.PODCAST, id));
    }

    private Podcast find(long id) {
        return repository.findById(id).orElseThrow(() -> new ContentNotFound(ContentType.PODCAST, id));
    }

    private Podcast findForUpdate(long id) {
        return repository.findForUpdate(id).orElseThrow(() -> new ContentNotFound(ContentType.PODCAST, id));
    }

    private void validateEpisodeNumbers(List<PodcastDto.EpisodeRequest> episodes) {
        Set<Integer> numbers = new HashSet<>();
        for (PodcastDto.EpisodeRequest episode : episodes) {
            if (!numbers.add(episode.number())) {
                throw new DuplicateEpisodeNumber(episode.number());
            }
        }
    }
}
