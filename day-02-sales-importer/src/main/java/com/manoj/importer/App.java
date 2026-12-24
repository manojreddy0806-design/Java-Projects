package com.manoj.importer;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

/** Command line front end: imports every .csv file in a folder and prints a report. */
public class App {
    private static final int QUEUE_SIZE = 1_000;

    public static void main(String[] args) throws IOException, InterruptedException {
        if (args.length < 1 || args.length > 2) {
            System.err.println("Usage: java -jar target/sales-importer-1.0.0.jar <folder> [threads]");
            System.exit(2);
        }
        int threads = args.length == 2 ? Integer.parseInt(args[1]) : Runtime.getRuntime().availableProcessors();
        ImportSummary summary = new SalesImporter(threads, QUEUE_SIZE).importFiles(csvFiles(Path.of(args[0])));
        System.out.println(report(summary));
        if (!summary.failedFiles().isEmpty()) System.exit(1); // lets a script notice the problem
    }

    static List<Path> csvFiles(Path folder) throws IOException {
        try (Stream<Path> files = Files.list(folder)) {
            return files.filter(f -> f.getFileName().toString().endsWith(".csv")).sorted().toList();
        }
    }

    static String report(ImportSummary summary) {
        StringBuilder out = new StringBuilder();
        out.append("Files read:      ").append(summary.filesRead()).append('\n');
        out.append("Files failed:    ").append(summary.failedFiles()).append('\n');
        out.append("Sales counted:   ").append(summary.salesCounted()).append('\n');
        out.append("Duplicates:      ").append(summary.duplicates()).append('\n');
        out.append("Conflicting ids: ").append(summary.conflictingIds()).append('\n');
        out.append("Lines rejected:  ").append(summary.linesRejected()).append('\n');
        out.append("Revenue by store\n");
        summary.revenueByStore().forEach((store, cents) ->
                out.append("  ").append(store).append(": $").append(BigDecimal.valueOf(cents, 2)).append('\n'));
        out.append("Top products:    ").append(summary.topProducts(3));
        return out.toString();
    }
}
