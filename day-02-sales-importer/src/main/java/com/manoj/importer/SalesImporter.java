package com.manoj.importer;

import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * Producer and consumer. A pool of threads reads the files and fills a queue, and the calling thread
 * empties it into the summary.
 */
public class SalesImporter {
    private static final Logger log = LogManager.getLogger(SalesImporter.class);

    private final int threads;
    private final int queueSize;

    public SalesImporter(int threads, int queueSize) {
        if (threads < 1 || queueSize < 1) throw new IllegalArgumentException("threads and queue size must be positive");
        this.threads = threads;
        this.queueSize = queueSize;
    }

    public ImportSummary importFiles(List<Path> files) throws InterruptedException {
        log.info("Importing {} files on {} threads", files.size(), threads);
        BlockingQueue<ImportMessage> queue = new ArrayBlockingQueue<>(queueSize);
        AtomicInteger number = new AtomicInteger();
        ExecutorService readers = Executors.newFixedThreadPool(threads,
                task -> new Thread(task, "reader-" + number.incrementAndGet()));
        try {
            for (Path file : files) readers.execute(new SalesFileReader(file, queue));
            return collect(queue, files.size());
        } finally {
            // Interrupts readers stuck on a full queue if collecting stopped early.
            readers.shutdownNow();
        }
    }

    /** Takes messages until every file has reported that it is finished. */
    private ImportSummary collect(BlockingQueue<ImportMessage> queue, int fileCount) throws InterruptedException {
        ImportSummary summary = new ImportSummary();
        int filesLeft = fileCount;
        while (filesLeft > 0) {
            ImportMessage message = queue.take(); // waits here when the queue is empty
            if (message instanceof Sale sale) {
                summary.add(sale);
            } else if (message instanceof FileResult file) {
                summary.add(file);
                filesLeft--;
            }
        }
        return summary;
    }
}
