package com.manoj.timetrack;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.ZoneId;

/** Walks the finished design through a few days at a made-up company and prints what happens. */
public class App {
    private static final ZoneId NEW_YORK = ZoneId.of("America/New_York");

    private final MemoryTimeBook book = new MemoryTimeBook();
    private final TimeClock clock = new TimeClock(book, this::now);
    private final Billing billing = new Billing(book);
    private LocalDateTime today = LocalDateTime.of(2026, 3, 2, 9, 0);

    public static void main(String[] args) {
        new App().run();
    }

    private void run() {
        Company studio = new Company("Mill City Web", NEW_YORK, new RoundUp(15));
        Member ana = studio.hire("Ana", Role.EMPLOYEE);
        Member raj = studio.hire("Raj", Role.MANAGER);
        Project website = studio.startProject("Website", "Harbor Cafe", Money.of("80"));
        Project menu = studio.startProject("Online menu", "Harbor Cafe", Money.of("65.50"));

        TimeEntry first = work(ana, website, "2026-03-02T09:00", "2026-03-02T12:05");
        TimeEntry second = work(ana, menu, "2026-03-03T13:00", "2026-03-03T14:40");
        website.changeRate(Money.of("90"));
        say("The Website rate is now " + website.hourlyRate() + " an hour");
        TimeEntry third = work(ana, website, "2026-03-04T09:00", "2026-03-04T11:00");

        attempt("Ana approves her own time", () -> first.approve(ana));
        first.approve(raj);
        second.approve(raj);
        attempt("Raj bills March too early", () -> billing.invoice(raj, "Harbor Cafe", YearMonth.of(2026, 3)));
        third.approve(raj);
        print(billing.invoice(raj, "Harbor Cafe", YearMonth.of(2026, 3)));
        attempt("Raj bills March again", () -> billing.invoice(raj, "Harbor Cafe", YearMonth.of(2026, 3)));

        Company rival = new Company("Canal Design", NEW_YORK, new RoundNearest(15));
        Member zoe = rival.hire("Zoe", Role.MANAGER);
        attempt("Zoe from Canal Design clocks in on Website", () -> clock.clockIn(zoe, website));
    }

    private Instant now() {
        return today.atZone(NEW_YORK).toInstant();
    }

    private TimeEntry work(Member member, Project project, String from, String to) {
        today = LocalDateTime.parse(from);
        clock.clockIn(member, project);
        today = LocalDateTime.parse(to);
        TimeEntry entry = clock.clockOut(member);
        say("%s worked on %s, %s to %s, billed as %s".formatted(
                member.name(), project.name(), from.replace('T', ' '), to.substring(11), hours(entry.billableTime())));
        return entry;
    }

    private static void attempt(String what, Runnable action) {
        try {
            action.run();
            throw new IllegalStateException("This should have been refused: " + what);
        } catch (TimeTrackException e) {
            say(what + " -> refused: " + e.getMessage());
        }
    }

    private static void print(Invoice invoice) {
        say("\nInvoice from " + invoice.company().name() + " to " + invoice.client() + ", " + invoice.month());
        for (InvoiceLine line : invoice.lines()) {
            say("  %-12s %5s x %-7s %9s".formatted(
                    line.project().name(), hours(line.time()), line.rate(), line.amount()));
        }
        say("  %-12s %25s\n".formatted("Total", invoice.total()));
    }

    private static String hours(Duration time) {
        return "%d:%02d".formatted(time.toHours(), time.toMinutesPart());
    }

    private static void say(String text) {
        System.out.println(text);
    }
}
