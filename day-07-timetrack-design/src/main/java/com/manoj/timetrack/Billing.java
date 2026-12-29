package com.manoj.timetrack;

import java.time.Duration;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Turns a month of approved time into an invoice. */
public class Billing {
    /** Time is added up per project and rate, so a rate change in mid-month gives two lines. */
    private record LineKey(Project project, Money rate) {}

    private final TimeBook book;

    public Billing(TimeBook book) {
        this.book = book;
    }

    /** Either the whole month is billed or nothing changes. */
    public Invoice invoice(Member manager, String client, YearMonth month) {
        Company company = manager.company();
        if (!manager.manages(company)) {
            throw new TimeTrackException(manager.name() + " is not a manager of " + company.name());
        }
        List<TimeEntry> unbilled = book.entriesOf(company).stream()
                .filter(e -> e.project().client().equals(client))
                .filter(e -> e.month().equals(month))
                .filter(e -> e.status() != EntryStatus.BILLED)
                .toList();
        if (unbilled.isEmpty()) throw new TimeTrackException("Nothing to bill " + client + " for " + month);

        long waiting = unbilled.stream().filter(e -> e.status() != EntryStatus.APPROVED).count();
        if (waiting > 0) {
            throw new TimeTrackException("Not approved yet for " + client + " in " + month + ": " + waiting);
        }

        Invoice invoice = new Invoice(company, client, month, lines(unbilled));
        unbilled.forEach(TimeEntry::markBilled); // last, so an error above leaves every entry as it was
        return invoice;
    }

    private static List<InvoiceLine> lines(List<TimeEntry> entries) {
        Map<LineKey, Duration> times = new LinkedHashMap<>();
        for (TimeEntry entry : entries) {
            times.merge(new LineKey(entry.project(), entry.rate()), entry.billableTime(), Duration::plus);
        }
        List<InvoiceLine> lines = new ArrayList<>();
        times.forEach((key, time) -> lines.add(new InvoiceLine(key.project(), key.rate(), time)));
        return lines;
    }
}
