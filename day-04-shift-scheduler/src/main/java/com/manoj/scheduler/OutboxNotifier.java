package com.manoj.scheduler;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import lombok.RequiredArgsConstructor;

/** Writes each message to a text file instead of sending it. Publishing a week again replaces its files. */
@RequiredArgsConstructor
public class OutboxNotifier implements Notifier {
    private final Path outbox;

    @Override
    public void send(String to, LocalDate weekStart, String message) throws IOException {
        Path folder = Files.createDirectories(outbox.resolve(weekStart.toString()));
        Files.writeString(folder.resolve(to + ".txt"), message);
    }
}
