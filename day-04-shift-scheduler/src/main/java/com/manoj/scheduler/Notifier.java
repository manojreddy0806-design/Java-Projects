package com.manoj.scheduler;

import java.io.IOException;
import java.time.LocalDate;

/** Tells one person about one week. */
public interface Notifier {
    void send(String to, LocalDate weekStart, String message) throws IOException;
}
