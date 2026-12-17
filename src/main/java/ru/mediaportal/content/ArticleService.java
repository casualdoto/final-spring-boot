package ru.mediaportal.content;

import java.util.List;
import java.util.Optional;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class ArticleService {
    private final ArticleRepository repository;
    private final ApplicationEventPublisher events;

    public ArticleService(ArticleRepository repository, ApplicationEventPublisher events) {
        this.repository = repository;
        this.events = events;
    }

    public List<ArticleDto.Response> list() {
        return repository.findAll(Sort.by("id")).stream().map(Article::toResponse).toList();
    }

    public ArticleDto.Response get(long id) {
        return find(id).toResponse();
    }

    public Optional<String> findTitle(long id) {
        return repository.findById(id).map(Article::title);
    }

    @Transactional
    public ArticleDto.Response create(ArticleDto.Request request) {
        return repository.save(new Article(request)).toResponse();
    }

    @Transactional
    public ArticleDto.Response update(long id, ArticleDto.Request request) {
        Article content = find(id);
        content.update(request);
        events.publishEvent(new ContentChanged(ContentType.ARTICLE, id));
        return content.toResponse();
    }

    @Transactional
    public void delete(long id) {
        repository.delete(find(id));
        events.publishEvent(new ContentChanged(ContentType.ARTICLE, id));
    }

    private Article find(long id) {
        return repository.findById(id).orElseThrow(() -> new ContentNotFound(ContentType.ARTICLE, id));
    }
}
