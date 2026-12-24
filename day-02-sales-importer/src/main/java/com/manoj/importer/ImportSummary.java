package com.manoj.importer;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * The running result of an import. It has no locks because only the thread that empties the queue
 * ever touches it. Files finish in a different order every time, so nothing here depends on order.
 */
public class ImportSummary {
    private final Set<Sale> sales = new HashSet<>();
    private final Set<String> ids = new HashSet<>();
    private final Set<String> conflictingIds = new TreeSet<>();
    private final List<FileResult> files = new ArrayList<>();
    private int duplicates;

    void add(Sale sale) {
        if (!sales.add(sale)) {
            duplicates++;
        } else if (!ids.add(sale.id())) {
            conflictingIds.add(sale.id());
        }
    }

    void add(FileResult file) {
        files.add(file);
    }

    /** Exact repeats of a sale that was already seen, such as a file sent twice. */
    public int duplicates() {
        return duplicates;
    }

    /** Ids used by two different sales. Neither is counted, because we cannot tell which is right. */
    public Set<String> conflictingIds() {
        return Set.copyOf(conflictingIds);
    }

    public int salesCounted() {
        return (int) counted().count();
    }

    public int linesRejected() {
        return files.stream().mapToInt(FileResult::rejected).sum();
    }

    public int filesRead() {
        return files.size() - failedFiles().size();
    }

    public List<String> failedFiles() {
        return files.stream().filter(FileResult::failed).map(FileResult::file).sorted().toList();
    }

    /** Revenue in cents for each store, in name order. */
    public Map<String, Long> revenueByStore() {
        return counted().collect(
                Collectors.groupingBy(Sale::store, TreeMap::new, Collectors.summingLong(Sale::totalCents)));
    }

    /** Units sold per SKU, best seller first. */
    public Map<String, Integer> topProducts(int limit) {
        Map<String, Integer> units = counted()
                .collect(Collectors.groupingBy(Sale::sku, Collectors.summingInt(Sale::quantity)));
        Comparator<Map.Entry<String, Integer>> mostUnits = Map.Entry.<String, Integer>comparingByValue().reversed();
        return units.entrySet().stream()
                .sorted(mostUnits.thenComparing(Map.Entry.comparingByKey()))
                .limit(limit)
                .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue, (a, b) -> a, LinkedHashMap::new));
    }

    private Stream<Sale> counted() {
        return sales.stream().filter(sale -> !conflictingIds.contains(sale.id()));
    }
}
