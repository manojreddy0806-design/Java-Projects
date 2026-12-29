package com.manoj.timetrack;

import java.time.YearMonth;
import java.util.List;

/** What one client owes a company for one month. */
public record Invoice(Company company, String client, YearMonth month, List<InvoiceLine> lines) {

    public Invoice {
        lines = List.copyOf(lines);
    }

    /** Adds up the lines as they are printed, so the total always matches them. */
    public Money total() {
        return lines.stream().map(InvoiceLine::amount).reduce(Money.of("0"), Money::plus);
    }
}
