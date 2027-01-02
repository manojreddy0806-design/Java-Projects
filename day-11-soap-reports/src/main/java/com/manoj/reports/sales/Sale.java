package com.manoj.reports.sales;

import java.math.BigDecimal;
import java.time.LocalDate;

/** One line of a sales file. The quantity is negative when a customer brought something back. */
public record Sale(LocalDate date, String sku, int quantity, BigDecimal unitPrice) {
    public boolean isReturn() { return quantity < 0; }

    public BigDecimal amount() { return unitPrice.multiply(BigDecimal.valueOf(quantity)); }
}
