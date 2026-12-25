package com.manoj.storedb;

import java.math.BigDecimal;

/** One line of the monthly report. */
public record ProductSales(String sku, int units, BigDecimal revenue) {}
