package com.manoj.catalog.products;

import java.time.LocalDate;
import java.util.Optional;

/** One kind of deal. To add another, write a class with this interface and @Component. Nothing else changes. */
public interface PriceRule {

    /** The deal this product gets on this day, or empty if it gets none. */
    Optional<Deal> dealFor(Product product, LocalDate day);
}
