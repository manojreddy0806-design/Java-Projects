package com.manoj.monthend;

import java.util.List;

/** How many stores were closed, and why the others are still open. */
public record CloseAllResult(int closed, List<Failure> failures) {
    public record Failure(String store, String reason) {}
}
