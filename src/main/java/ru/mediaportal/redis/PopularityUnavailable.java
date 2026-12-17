package ru.mediaportal.redis;

public class PopularityUnavailable extends RuntimeException {
    public PopularityUnavailable(Throwable cause) {
        super("Popularity ranking is temporarily unavailable", cause);
    }
}
