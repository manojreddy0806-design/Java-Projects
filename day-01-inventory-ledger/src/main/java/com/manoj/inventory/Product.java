package com.manoj.inventory;

import java.io.Serializable;

/** A product the store carries. Prices are in cents, so totals never suffer floating-point error. */
public record Product(String sku, String name, long priceCents, int reorderLevel) implements Serializable {

    public Product {
        if (sku == null || sku.isBlank()) throw new IllegalArgumentException("sku is required");
        if (name == null || name.isBlank()) throw new IllegalArgumentException("name is required");
        if (priceCents < 0) throw new IllegalArgumentException("price cannot be negative");
        if (reorderLevel < 0) throw new IllegalArgumentException("reorder level cannot be negative");
    }
}
