package com.manoj.catalog.products;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** Everything except phones costs less on Saturday and Sunday. */
@Component
class WeekendRule implements PriceRule {
    private final int percent;

    WeekendRule(@Value("${catalog.weekend-percent}") int percent) {
        this.percent = percent;
    }

    @Override
    public Optional<Deal> dealFor(Product product, LocalDate day) {
        boolean weekend = day.getDayOfWeek() == DayOfWeek.SATURDAY || day.getDayOfWeek() == DayOfWeek.SUNDAY;
        return weekend && product.category() != Category.PHONES
                ? Optional.of(Deal.percentOff(percent, "Weekend deal", product))
                : Optional.empty();
    }
}
