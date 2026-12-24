package com.manoj.importer;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;

/** One line of a sales file. Prices are in cents, so totals never suffer floating-point error. */
public record Sale(String id, String store, LocalDate date, String sku, int quantity, long unitPriceCents)
        implements ImportMessage {

    public static final String HEADER = "sale_id,store,date,sku,quantity,unit_price";

    // No real phone store sale is this big, so anything above it is a typing mistake.
    private static final int MAX_QUANTITY = 1_000;
    private static final long MAX_PRICE_CENTS = 1_000_000;

    public Sale {
        if (id.isBlank()) throw new IllegalArgumentException("sale id is missing");
        if (store.isBlank()) throw new IllegalArgumentException("store is missing");
        if (sku.isBlank()) throw new IllegalArgumentException("sku is missing");
        if (quantity < 1 || quantity > MAX_QUANTITY) {
            throw new IllegalArgumentException("quantity must be 1 to " + MAX_QUANTITY);
        }
        if (unitPriceCents < 0 || unitPriceCents > MAX_PRICE_CENTS) {
            throw new IllegalArgumentException("price is out of range");
        }
    }

    /** Reads one CSV line. Throws IllegalArgumentException with a readable reason if it is bad. */
    public static Sale parse(String line) {
        String[] p = line.split(",", -1);
        if (p.length != 6) throw new IllegalArgumentException("expected 6 columns, found " + p.length);
        try {
            long cents = new BigDecimal(p[5].trim()).movePointRight(2).longValueExact();
            return new Sale(p[0].trim(), p[1].trim(), LocalDate.parse(p[2].trim()), p[3].trim(),
                    Integer.parseInt(p[4].trim()), cents);
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("date must look like 2026-01-31", e);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("quantity or price is not a number", e);
        } catch (ArithmeticException e) {
            throw new IllegalArgumentException("price must be in whole cents", e);
        }
    }

    public long totalCents() {
        return quantity * unitPriceCents;
    }
}
