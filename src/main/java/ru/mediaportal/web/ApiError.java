package ru.mediaportal.web;

import java.util.List;

public record ApiError(int status, String message, List<Violation> violations) {
    public record Violation(String field, String message) {
    }
}
