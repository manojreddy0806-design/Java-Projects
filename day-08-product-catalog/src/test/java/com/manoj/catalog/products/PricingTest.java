package com.manoj.catalog.products;

import static org.junit.jupiter.api.Assertions.*;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/** The rules are plain Java classes, so these tests need no Spring. */
class PricingTest {
    private static final String MONDAY = "2026-03-02";
    private static final String SATURDAY = "2026-03-07";
    private static final String SUNDAY = "2026-03-08";

    @Test
    void chargesTheRegularPriceWithoutADeal() {
        assertEquals(new BigDecimal("29.99"), offer(Category.CASES, false, MONDAY).priceToday());
        assertNull(offer(Category.CASES, false, MONDAY).deal());
    }

    @Test
    void weekendDealIsForEverythingExceptPhones() {
        for (String day : List.of(SATURDAY, SUNDAY)) {
            assertEquals(new BigDecimal("25.49"), offer(Category.CASES, false, day).priceToday());
            assertEquals("Weekend deal, 15% off", offer(Category.CASES, false, day).deal());
            assertNull(offer(Category.PHONES, false, day).deal());
        }
    }

    @Test
    void twoDealsGiveTheLowerPriceAndAreNotAddedTogether() {
        Offer offer = offer(Category.CASES, true, SATURDAY);
        assertEquals(new BigDecimal("20.99"), offer.priceToday());
        assertEquals("Clearance, 30% off", offer.deal());
    }

    @Test
    void aRuleCannotRaiseThePrice() {
        PriceRule wrong = (product, day) -> Optional.of(new Deal("Wrong", new BigDecimal("50.00")));
        Offer offer = new Pricing(List.of(wrong), on(MONDAY)).offer(product(Category.CASES, false));
        assertEquals(new BigDecimal("29.99"), offer.priceToday());
        assertNull(offer.deal());
    }

    private static Offer offer(Category category, boolean clearance, String day) {
        List<PriceRule> rules = List.of(new WeekendRule(15), new ClearanceRule(30));
        return new Pricing(rules, on(day)).offer(product(category, clearance));
    }

    private static Product product(Category category, boolean clearance) {
        return new Product("TEST-1", "Test", category, new BigDecimal("29.99"), clearance, 1);
    }

    private static Clock on(String day) {
        return Clock.fixed(LocalDate.parse(day).atTime(12, 0).toInstant(ZoneOffset.UTC), ZoneOffset.UTC);
    }
}
