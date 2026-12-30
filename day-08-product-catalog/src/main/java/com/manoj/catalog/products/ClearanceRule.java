package com.manoj.catalog.products;

import java.time.LocalDate;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** Products that are being sold off cost less every day. */
@Component
class ClearanceRule implements PriceRule {
    private final int percent;

    ClearanceRule(@Value("${catalog.clearance-percent}") int percent) {
        this.percent = percent;
    }

    @Override
    public Optional<Deal> dealFor(Product product, LocalDate day) {
        return product.clearance()
                ? Optional.of(Deal.percentOff(percent, "Clearance", product))
                : Optional.empty();
    }
}
