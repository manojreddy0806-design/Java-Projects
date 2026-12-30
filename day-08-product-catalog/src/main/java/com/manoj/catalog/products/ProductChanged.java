package com.manoj.catalog.products;

/** Published after a change is saved. A new product has no before, and a removed one has no after. */
public record ProductChanged(Product before, Product after) {

    public String sku() {
        return after != null ? after.sku() : before.sku();
    }
}
