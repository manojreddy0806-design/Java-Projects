package com.manoj.inventory;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Stock for one store. Methods are synchronized because "check stock, then sell" must happen as
 * one step: otherwise two tills could both sell the last phone.
 */
public class Inventory implements Serializable {
    private static final long serialVersionUID = 1L;

    private final Map<String, Product> products = new HashMap<>();
    private final Map<String, Integer> stock = new HashMap<>();
    private final List<Movement> ledger = new ArrayList<>();

    public synchronized void add(Product product) {
        if (products.putIfAbsent(product.sku(), product) != null) {
            throw new InventoryException("Product already exists: " + product.sku());
        }
        stock.put(product.sku(), 0);
    }

    public synchronized void receive(String sku, int quantity) {
        record(new Movement(find(sku).sku(), Movement.Type.RECEIVED, quantity));
    }
    
    public synchronized void returnItem(String sku, int quantity) {
        record(new Movement(find(sku).sku(), Movement.Type.RETURNED, quantity));
    }

    public synchronized void sell(String sku, int quantity) {
        Movement sale = new Movement(find(sku).sku(), Movement.Type.SOLD, quantity);
        int available = stock.get(sku);
        if (quantity > available) {
            throw new InventoryException("Cannot sell " + quantity + " of " + sku + ", only " + available + " in stock");
        }
        record(sale);
    }

    public synchronized int stockOf(String sku) {
        return stock.get(find(sku).sku());
    }

    /** Products at or below their reorder level, lowest stock first. */
    public synchronized List<Product> lowStock() {
        return products.values().stream()
                .filter(p -> stock.get(p.sku()) <= p.reorderLevel())
                .sorted(Comparator.comparingInt((Product p) -> stock.get(p.sku())).thenComparing(Product::sku))
                .toList();
    }

    /** Units sold per SKU, best seller first. */
    public synchronized Map<String, Integer> bestSellers(int limit) {
        Map<String, Integer> sold = ledger.stream()
                .filter(m -> m.type() == Movement.Type.SOLD)
                .collect(Collectors.groupingBy(Movement::sku, Collectors.summingInt(Movement::quantity)));
        return sold.entrySet().stream()
                .sorted(Map.Entry.<String, Integer>comparingByValue().reversed().thenComparing(Map.Entry.comparingByKey()))
                .limit(limit)
                .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue, (a, b) -> a, LinkedHashMap::new));
    }

    public synchronized long stockValueCents() {
        return products.values().stream().mapToLong(p -> p.priceCents() * stock.get(p.sku())).sum();
    }

    /** A copy, so callers cannot change history. */
    public synchronized List<Movement> ledger() {
        return List.copyOf(ledger);
    }

    private void record(Movement movement) {
        stock.merge(movement.sku(), movement.stockChange(), Math::addExact);
        ledger.add(movement);
    }

    private Product find(String sku) {
        Product product = products.get(sku);
        if (product == null) throw new InventoryException("Unknown product: " + sku);
        return product;
    }
}
