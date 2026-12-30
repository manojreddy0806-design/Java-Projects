package com.manoj.catalog.products;

import java.math.BigDecimal;

/** A product with what it costs today. The deal is null when today's price is the regular price. */
public record Offer(Product product, BigDecimal priceToday, String deal) {}
