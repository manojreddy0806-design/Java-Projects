package com.manoj.catalog.products;

import java.math.BigDecimal;
import java.util.Locale;

/** What a shopper is looking for. A null category or highest price means any. */
public record Search(String text, Category category, BigDecimal maxPrice, Sort sort) {

    public Search {
        text = text == null ? "" : text.strip();
    }

    /** Compares the highest price with today's price, because that is what the shopper pays. */
    boolean matches(Offer offer) {
        Product product = offer.product();
        return (category == null || product.category() == category)
                && (maxPrice == null || offer.priceToday().compareTo(maxPrice) <= 0)
                && (product.sku() + " " + product.name()).toLowerCase(Locale.ROOT)
                        .contains(text.toLowerCase(Locale.ROOT));
    }
}
