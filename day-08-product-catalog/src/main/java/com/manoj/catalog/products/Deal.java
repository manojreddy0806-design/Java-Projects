package com.manoj.catalog.products;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** A lower price and the reason for it. */
public record Deal(String name, BigDecimal price) {

    static Deal percentOff(int percent, String name, Product product) {
        BigDecimal price = product.price()
                .multiply(BigDecimal.valueOf(100 - percent))
                .divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
        return new Deal(name + ", " + percent + "% off", price);
    }
}
