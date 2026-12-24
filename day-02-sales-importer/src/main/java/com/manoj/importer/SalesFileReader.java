package com.manoj.importer;

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.BlockingQueue;
import org.apache.logging.log4j.CloseableThreadContext;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/** Reads one file and puts its sales on the queue. Several of these run at the same time. */
class SalesFileReader implements Runnable {
    private static final Logger log = LogManager.getLogger(SalesFileReader.class);

    private final Path file;
    private final BlockingQueue<ImportMessage> queue;
    private int accepted;
    private int rejected;

    SalesFileReader(Path file, BlockingQueue<ImportMessage> queue) {
        this.file = file;
        this.queue = queue;
    }

    @Override
    public void run() {
        String name = file.getFileName().toString();
        // Every log line written inside this block is tagged with the file name.
        try (CloseableThreadContext.Instance tag = CloseableThreadContext.put("file", name)) {
            boolean failed = false;
            try {
                readLines();
                log.info("Finished: {} accepted, {} rejected", accepted, rejected);
            } catch (IOException | RuntimeException e) {
                failed = true;
                log.error("Could not read the whole file: {}", e.toString(), e);
            }
            // Always sent, even after a failure, because the importer waits for one per file.
            queue.put(new FileResult(name, accepted, rejected, failed));
        } catch (InterruptedException e) {
            // The import was cancelled and nobody is listening to the queue any more.
            Thread.currentThread().interrupt();
        }
    }

    private void readLines() throws IOException, InterruptedException {
        try (BufferedReader in = Files.newBufferedReader(file)) {
            if (!Sale.HEADER.equals(in.readLine())) throw new IOException("First line must be " + Sale.HEADER);
            int lineNumber = 1;
            String line;
            while ((line = in.readLine()) != null) {
                lineNumber++;
                if (line.isBlank()) continue;
                Sale sale;
                try {
                    sale = Sale.parse(line);
                } catch (IllegalArgumentException e) {
                    rejected++;
                    log.warn("Line {} rejected: {}", lineNumber, e.getMessage());
                    continue;
                }
                queue.put(sale); // waits here when the queue is full
                accepted++;
            }
        }
    }
}
