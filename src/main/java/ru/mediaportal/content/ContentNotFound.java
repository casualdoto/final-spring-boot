package ru.mediaportal.content;

public class ContentNotFound extends RuntimeException {
    public ContentNotFound(ContentType type, long id) {
        super(type + " " + id + " was not found");
    }
}
