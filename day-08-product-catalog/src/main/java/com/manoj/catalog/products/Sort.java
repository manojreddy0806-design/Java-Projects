package com.manoj.catalog.products;

import java.util.Comparator;

public enum Sort {
    NAME("Name", Comparator.comparing(offer -> offer.product().name(), String.CASE_INSENSITIVE_ORDER)),
    PRICE_LOW("Lowest price", Comparator.comparing(Offer::priceToday)),
    PRICE_HIGH("Highest price", Comparator.comparing(Offer::priceToday).reversed());

    private final String label;
    private final Comparator<Offer> order;

    Sort(String label, Comparator<Offer> order) {
        this.label = label;
        this.order = order;
    }

    public String label() {
        return label;
    }

    Comparator<Offer> order() {
        return order;
    }
}
