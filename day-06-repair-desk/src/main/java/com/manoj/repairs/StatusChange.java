package com.manoj.repairs;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** One line of a ticket's history. */
public record StatusChange(Status status, String note, LocalDateTime changedAt) {
    static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("MMM d yyyy, HH:mm", Locale.US);

    public String changed() {
        return TIME.format(changedAt);
    }
}
