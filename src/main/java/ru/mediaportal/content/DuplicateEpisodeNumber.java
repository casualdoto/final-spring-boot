package ru.mediaportal.content;

public class DuplicateEpisodeNumber extends RuntimeException {
    public DuplicateEpisodeNumber(int number) {
        super("Episode number " + number + " appears more than once");
    }
}
