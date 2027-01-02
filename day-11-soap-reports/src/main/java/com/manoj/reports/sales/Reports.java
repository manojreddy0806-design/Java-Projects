package com.manoj.reports.sales;

import com.manoj.reports.sales.NoReportException.Reason;
import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/** Adds up sales. It knows nothing about SOAP, and never changes, so many requests can use it at once. */
public class Reports {
    public record Month(int sales, int returns, int units, BigDecimal revenue, List<Product> products) {}

    public record Product(String sku, int units, BigDecimal revenue) {}

    public record Ranked(int place, String store, BigDecimal revenue) {}

    private final Map<String, List<Sale>> stores;

    public Reports(Map<String, List<Sale>> stores) { this.stores = Map.copyOf(stores); }

    public List<String> stores() { return stores.keySet().stream().sorted().toList(); }

    public Month month(String store, YearMonth month) throws NoReportException {
        if (!stores.containsKey(store)) {
            throw new NoReportException(Reason.UNKNOWN_STORE, "Unknown store: " + store);
        }
        List<Sale> sales = salesIn(store, month);
        if (sales.isEmpty()) {
            throw new NoReportException(Reason.NO_SALES, "No sales for " + store + " in " + month);
        }
        int returns = (int) sales.stream().filter(Sale::isReturn).count();
        return new Month(sales.size() - returns, returns, units(sales), revenue(sales), products(sales));
    }

    /** Best store first. Stores with the same revenue share a place, and the next place is skipped. */
    public List<Ranked> rank(YearMonth month) throws NoReportException {
        if (stores().stream().allMatch(store -> salesIn(store, month).isEmpty())) {
            throw new NoReportException(Reason.NO_SALES, "No sales in " + month);
        }
        List<Ranked> ranking = new ArrayList<>();
        stores().stream()
                .map(store -> new Ranked(0, store, revenue(salesIn(store, month))))
                .sorted(Comparator.comparing(Ranked::revenue).reversed().thenComparing(Ranked::store))
                .forEach(next -> {
                    Ranked last = ranking.isEmpty() ? null : ranking.get(ranking.size() - 1);
                    boolean tied = last != null && last.revenue().equals(next.revenue());
                    int place = tied ? last.place() : ranking.size() + 1;
                    ranking.add(new Ranked(place, next.store(), next.revenue()));
                });
        return ranking;
    }

    private List<Sale> salesIn(String store, YearMonth month) {
        return stores.get(store).stream().filter(sale -> YearMonth.from(sale.date()).equals(month)).toList();
    }

    /** The product that brought in the most comes first. */
    private static List<Product> products(List<Sale> sales) {
        return sales.stream().collect(Collectors.groupingBy(Sale::sku)).entrySet().stream()
                .map(entry -> new Product(entry.getKey(), units(entry.getValue()), revenue(entry.getValue())))
                .sorted(Comparator.comparing(Product::revenue).reversed().thenComparing(Product::sku))
                .toList();
    }

    private static int units(List<Sale> sales) { return sales.stream().mapToInt(Sale::quantity).sum(); }

    /** Always has 2 decimals, so 20 and 20.00 are equal and look the same in the XML. */
    private static BigDecimal revenue(List<Sale> sales) {
        return sales.stream().map(Sale::amount).reduce(BigDecimal.ZERO, BigDecimal::add).setScale(2);
    }
}
