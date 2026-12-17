package ru.mediaportal.content;

import java.time.LocalDate;

import jakarta.persistence.*;

@Entity
@Table(name = "articles")
public class Article {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String title;
    @Column(columnDefinition = "text")
    private String text;
    private String author;
    private LocalDate publicationDate;

    protected Article() {
    }

    Article(ArticleDto.Request request) {
        update(request);
    }

    void update(ArticleDto.Request request) {
        title = request.title();
        text = request.text();
        author = request.author();
        publicationDate = request.publicationDate();
    }

    String title() {
        return title;
    }

    ArticleDto.Response toResponse() {
        return new ArticleDto.Response(id, title, text, author, publicationDate);
    }
}
