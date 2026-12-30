package com.manoj.catalog.products;

import java.math.BigDecimal;

/**
 * One product as staff entered it. The price is the regular price, before any deal.
 * The version goes up by one with every change.
 */
public record Product(String sku, String name, Category category, BigDecimal price, boolean clearance, int version) {

    Product withVersion(int newVersion) {
        return new Product(sku, name, category, price, clearance, newVersion);
    }
}
