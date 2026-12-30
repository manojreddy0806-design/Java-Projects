package com.manoj.catalog.products;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/** Writes one line to changes.log for every change. The Catalog does not know this class exists. */
@Component
class ChangeLog {
    private static final Logger LOG = LoggerFactory.getLogger(ChangeLog.class);
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final Path file;
    private final Clock clock;

    ChangeLog(@Value("${catalog.dir}") String dir, Clock clock) {
        this.file = Path.of(dir, "changes.log");
        this.clock = clock;
    }

    /**
     * Spring runs this inside the request that made the change. The product is already saved by then,
     * so a problem here is logged and must not make the change look as if it failed.
     */
    @EventListener
    synchronized void write(ProductChanged change) {
        String line = LocalDateTime.now(clock).format(TIME)
                + " " + change.sku() + " " + describe(change) + System.lineSeparator();
        try {
            Files.writeString(file, line, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException e) {
            LOG.error("Could not write to {}: {}", file, line.strip(), e);
        }
    }

    private static String describe(ProductChanged change) {
        Product before = change.before();
        Product after = change.after();
        if (before == null) return "added at " + after.price();
        if (after == null) return "removed";
        if (before.price().compareTo(after.price()) != 0) {
            return "price " + before.price() + " -> " + after.price();
        }
        return "details changed";
    }
}
