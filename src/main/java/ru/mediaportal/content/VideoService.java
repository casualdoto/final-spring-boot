package ru.mediaportal.content;

import java.util.List;
import java.util.Optional;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class VideoService {
    private final VideoRepository repository;
    private final ApplicationEventPublisher events;

    public VideoService(VideoRepository repository, ApplicationEventPublisher events) {
        this.repository = repository;
        this.events = events;
    }

    public List<VideoDto.Response> list() {
        return repository.findAll(Sort.by("id")).stream().map(Video::toResponse).toList();
    }

    public VideoDto.Response get(long id) {
        return find(id).toResponse();
    }

    public Optional<String> findTitle(long id) {
        return repository.findById(id).map(Video::title);
    }

    @Transactional
    public VideoDto.Response create(VideoDto.Request request) {
        return repository.save(new Video(request)).toResponse();
    }

    @Transactional
    public VideoDto.Response update(long id, VideoDto.Request request) {
        Video content = find(id);
        content.update(request);
        events.publishEvent(new ContentChanged(ContentType.VIDEO, id));
        return content.toResponse();
    }

    @Transactional
    public void delete(long id) {
        repository.delete(find(id));
        events.publishEvent(new ContentChanged(ContentType.VIDEO, id));
    }

    private Video find(long id) {
        return repository.findById(id).orElseThrow(() -> new ContentNotFound(ContentType.VIDEO, id));
    }
}
