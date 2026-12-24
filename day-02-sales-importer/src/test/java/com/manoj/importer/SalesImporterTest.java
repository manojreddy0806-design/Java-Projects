package com.manoj.importer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.core.LogEvent;
import org.apache.logging.log4j.core.Logger;
import org.apache.logging.log4j.core.appender.AbstractAppender;
import org.apache.logging.log4j.core.config.Property;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;

/** The timeout turns a deadlock into a failed test instead of a build that never ends. */
@Timeout(30)
class SalesImporterTest {
    @TempDir
    Path folder;

    @Test
    void addsUpSalesFromSeveralFiles() throws Exception {
        write("a.csv", "1,Lowell,2026-01-05,IP15,2,799.99", "2,Lowell,2026-01-05,CASE,1,19.99");
        write("b.csv", "3,Boston,2026-01-05,CASE,3,19.99");
        ImportSummary summary = importFolder(2, 10);
        assertEquals(Map.of("Lowell", 161_997L, "Boston", 5_997L), summary.revenueByStore());
        assertEquals(List.of("CASE", "IP15"), new ArrayList<>(summary.topProducts(5).keySet()));
        assertEquals(2, summary.filesRead());
    }

    @Test
    void manyReadersAndATinyQueueLoseNothing() throws Exception {
        for (int f = 0; f < 40; f++) {
            String[] lines = new String[250];
            for (int i = 0; i < lines.length; i++) lines[i] = f + "-" + i + ",Lowell,2026-01-05,CASE,1,0.01";
            write("file" + f + ".csv", lines);
        }
        ImportSummary summary = importFolder(8, 1);
        assertEquals(10_000, summary.salesCounted());
        assertEquals(Map.of("Lowell", 10_000L), summary.revenueByStore());
        assertEquals(40, summary.filesRead());
    }

    @Test
    void aFileSentTwiceIsCountedOnce() throws Exception {
        write("a.csv", "1,Lowell,2026-01-05,CASE,1,19.99");
        write("a-again.csv", "1,Lowell,2026-01-05,CASE,1,19.99");
        ImportSummary summary = importFolder(2, 10);
        assertEquals(1, summary.salesCounted());
        assertEquals(1, summary.duplicates());
    }

    @Test
    void twoDifferentSalesWithOneIdAreBothLeftOut() throws Exception {
        write("a.csv", "1,Lowell,2026-01-05,CASE,1,19.99", "2,Lowell,2026-01-05,CASE,1,19.99");
        write("b.csv", "1,Lowell,2026-01-05,CASE,5,19.99");
        ImportSummary summary = importFolder(2, 10);
        assertEquals(Set.of("1"), summary.conflictingIds());
        assertEquals(Map.of("Lowell", 1_999L), summary.revenueByStore());
    }

    @Test
    void aBrokenFileDoesNotStopTheOthers() throws Exception {
        write("good.csv", "1,Lowell,2026-01-05,CASE,1,19.99");
        Files.writeString(folder.resolve("wrong-header.csv"), "hello\n");
        Files.writeString(folder.resolve("empty.csv"), "");
        Files.write(folder.resolve("not-text.csv"), new byte[] {(byte) 0xff, (byte) 0xfe, 0});
        ImportSummary summary = importFolder(2, 10);
        assertEquals(List.of("empty.csv", "not-text.csv", "wrong-header.csv"), summary.failedFiles());
        assertEquals(1, summary.salesCounted());
    }

    @Test
    void rejectedLinesAreLoggedWithTheirFileAndLineNumber() throws Exception {
        write("a.csv", "1,Lowell,2026-01-05,CASE,1,19.99", "2,Lowell,2026-01-05,CASE,-1,19.99");
        List<String> warnings = new CopyOnWriteArrayList<>();
        AbstractAppender recorder = new AbstractAppender("Recorder", null, null, true, Property.EMPTY_ARRAY) {
            @Override
            public void append(LogEvent event) {
                if (event.getLevel() == org.apache.logging.log4j.Level.WARN) {
                    warnings.add(event.getContextData().getValue("file") + ": " + event.getMessage().getFormattedMessage());
                }
            }
        };
        recorder.start();
        Logger logger = (Logger) LogManager.getLogger(SalesFileReader.class);
        logger.addAppender(recorder);
        try {
            assertEquals(1, importFolder(2, 10).linesRejected());
        } finally {
            logger.removeAppender(recorder);
        }
        assertEquals(List.of("a.csv: Line 3 rejected: quantity must be 1 to 1000"), warnings);
    }

    @Test
    void cancellingAnImportStopsTheReaders() throws Exception {
        String[] lines = new String[500];
        for (int i = 0; i < lines.length; i++) lines[i] = i + ",Lowell,2026-01-05,CASE,1,19.99";
        write("a.csv", lines);
        Thread.currentThread().interrupt();
        assertThrows(InterruptedException.class, () -> importFolder(1, 1));
        while (readersRunning()) Thread.sleep(10); // the class timeout fails the test if they never stop
        assertFalse(readersRunning());
    }

    @Test
    void anEmptyFolderGivesAnEmptyReport() throws Exception {
        ImportSummary summary = importFolder(2, 10);
        assertEquals(0, summary.salesCounted());
        assertTrue(App.report(summary).contains("Files read:      0"));
    }

    private ImportSummary importFolder(int threads, int queueSize) throws IOException, InterruptedException {
        return new SalesImporter(threads, queueSize).importFiles(App.csvFiles(folder));
    }

    private static boolean readersRunning() {
        return Thread.getAllStackTraces().keySet().stream().anyMatch(t -> t.getName().startsWith("reader-"));
    }

    private void write(String name, String... lines) throws IOException {
        String text = Sale.HEADER + "\n" + String.join("\n", lines) + "\n";
        Files.writeString(folder.resolve(name), text, StandardCharsets.UTF_8);
    }
}
