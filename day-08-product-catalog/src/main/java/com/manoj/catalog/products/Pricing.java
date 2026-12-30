package com.manoj.catalog.products;

import java.time.Clock;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Service;

/** Finds today's price. Deals are never added together: the customer gets the one with the lowest price. */
@Service
public class Pricing {
    private final List<PriceRule> rules;
    private final Clock clock;

    /** Spring passes in every PriceRule bean it knows about. */
    public Pricing(List<PriceRule> rules, Clock clock) {
        this.rules = rules;
        this.clock = clock;
    }

    public Offer offer(Product product) {
        LocalDate today = LocalDate.now(clock);
        return rules.stream()
                .map(rule -> rule.dealFor(product, today))
                .flatMap(Optional::stream)
                .filter(deal -> deal.price().compareTo(product.price()) < 0)
                .min(Comparator.comparing(Deal::price))
                .map(deal -> new Offer(product, deal.price(), deal.name()))
                .orElse(new Offer(product, product.price(), null));
    }
}
