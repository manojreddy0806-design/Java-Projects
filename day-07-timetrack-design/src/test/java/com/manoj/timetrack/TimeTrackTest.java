package com.manoj.timetrack;

import static org.junit.jupiter.api.Assertions.*;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.List;
import org.junit.jupiter.api.Test;

/** The rules from the design, tried on real objects. */
class TimeTrackTest {
    private static final ZoneId NEW_YORK = ZoneId.of("America/New_York");
    private static final YearMonth MARCH = YearMonth.of(2026, 3);

    private Instant now;
    private final TimeBook book = new MemoryTimeBook();
    private final TimeClock clock = new TimeClock(book, () -> now);
    private final Billing billing = new Billing(book);

    private final Company studio = new Company("Mill City Web", NEW_YORK, new RoundUp(15));
    private final Member ana = studio.hire("Ana", Role.EMPLOYEE);
    private final Member raj = studio.hire("Raj", Role.MANAGER);
    private final Project website = studio.startProject("Website", "Harbor Cafe", Money.of("80"));

    private final Company rival = new Company("Canal Design", NEW_YORK, new RoundNearest(15));
    private final Member zoe = rival.hire("Zoe", Role.MANAGER);

    @Test
    void nobodyIsClockedInTwice() {
        at("2026-03-02T09:00");
        TimeEntry entry = clock.clockIn(ana, website);

        refused("Ana is already clocked in on Website", () -> clock.clockIn(ana, website));
        assertEquals(List.of(entry), book.entriesOf(studio));

        assertSame(entry, clock.clockOut(ana));
        refused("Ana is not clocked in", () -> clock.clockOut(ana));
    }

    @Test
    void companiesCannotReachEachOther() {
        at("2026-03-02T09:00");
        refused("Zoe cannot work on a project of another company", () -> clock.clockIn(zoe, website));
        TimeEntry entry = work(ana, website, "2026-03-02T09:00", "2026-03-02T10:00");

        refused("Zoe is not a manager of Mill City Web", () -> entry.approve(zoe));
        entry.approve(raj);
        refused("Nothing to bill Harbor Cafe for 2026-03", () -> billing.invoice(zoe, "Harbor Cafe", MARCH));
        assertTrue(book.entriesOf(rival).isEmpty());
    }

    @Test
    void onlyAnotherManagerApprovesTime() {
        TimeEntry entry = work(raj, website, "2026-03-02T09:00", "2026-03-02T10:00");

        refused("Ana is not a manager of Mill City Web", () -> entry.approve(ana));
        refused("Nobody can approve their own time", () -> entry.approve(raj));
        assertNull(entry.approvedBy());

        Member mia = studio.hire("Mia", Role.MANAGER);
        entry.approve(mia);
        assertSame(mia, entry.approvedBy());
    }

    @Test
    void aNewRateOnlyCountsForTimeStartedLater() {
        approved(ana, website, "2026-03-02T09:00", "2026-03-02T10:00");
        approved(ana, website, "2026-03-03T09:00", "2026-03-03T10:30");
        website.changeRate(Money.of("90"));
        approved(ana, website, "2026-03-04T09:00", "2026-03-04T10:00");

        Invoice invoice = billing.invoice(raj, "Harbor Cafe", MARCH);

        assertEquals(List.of(
                new InvoiceLine(website, Money.of("80"), Duration.ofMinutes(150)),
                new InvoiceLine(website, Money.of("90"), Duration.ofHours(1))), invoice.lines());
        assertEquals(Money.of("290"), invoice.total());
    }

    @Test
    void aMonthIsBilledOnceAndOnlyWhenAllOfItIsApproved() {
        TimeEntry first = approved(ana, website, "2026-03-02T09:00", "2026-03-02T10:00");
        TimeEntry second = work(ana, website, "2026-03-03T09:00", "2026-03-03T10:00");

        refused("Not approved yet for Harbor Cafe in 2026-03: 1", () -> billing.invoice(raj, "Harbor Cafe", MARCH));
        assertEquals(EntryStatus.APPROVED, first.status()); // the refused invoice changed nothing

        second.approve(raj);
        refused("Ana is not a manager of Mill City Web", () -> billing.invoice(ana, "Harbor Cafe", MARCH));
        assertEquals(Money.of("160"), billing.invoice(raj, "Harbor Cafe", MARCH).total());
        refused("Nothing to bill Harbor Cafe for 2026-03", () -> billing.invoice(raj, "Harbor Cafe", MARCH));
    }

    @Test
    void otherClientsAndMonthsStayOffTheInvoice() {
        Project shop = studio.startProject("Shop", "Book Nook", Money.of("50"));
        approved(ana, website, "2026-03-02T09:00", "2026-03-02T10:00");
        TimeEntry otherClient = approved(ana, shop, "2026-03-03T09:00", "2026-03-03T10:00");
        // Past midnight, and already April in UTC when it starts, but still March in New York.
        approved(ana, website, "2026-03-31T23:00", "2026-04-01T01:00");
        TimeEntry april = work(ana, website, "2026-04-01T09:00", "2026-04-01T10:00");

        assertEquals(Money.of("240"), billing.invoice(raj, "Harbor Cafe", MARCH).total());
        assertEquals(EntryStatus.APPROVED, otherClient.status());
        assertEquals(EntryStatus.FINISHED, april.status());
    }

    @Test
    void theNightTheClocksGoBackHasAnExtraHour() {
        TimeEntry entry = work(ana, website, "2026-11-01T00:00", "2026-11-01T03:00");
        assertEquals(Duration.ofHours(4), entry.billableTime());
    }

    @Test
    void timeCannotEndBeforeItStarts() {
        at("2026-03-02T09:00");
        TimeEntry entry = clock.clockIn(ana, website);
        refused("Ana is still clocked in", entry::billableTime);
        at("2026-03-02T08:59");
        refused("Time cannot end before it starts", () -> clock.clockOut(ana));
        assertEquals(EntryStatus.RUNNING, entry.status());
    }

    @Test
    void eachRoundingRuleHandlesItsEdges() {
        RoundingRule up = new RoundUp(15);
        assertEquals(Duration.ZERO, up.round(Duration.ZERO));
        assertEquals(Duration.ofMinutes(15), up.round(Duration.ofMinutes(15)));
        assertEquals(Duration.ofMinutes(30), up.round(Duration.ofSeconds(15 * 60 + 1)));

        RoundingRule nearest = new RoundNearest(15);
        assertEquals(Duration.ZERO, nearest.round(Duration.ofSeconds(7 * 60 + 29)));
        assertEquals(Duration.ofMinutes(15), nearest.round(Duration.ofSeconds(7 * 60 + 30)));
        assertEquals(Duration.ofMinutes(15), nearest.round(Duration.ofMinutes(22)));

        refused("A block must be at least 1 minute", () -> new RoundUp(0));
        refused("A block must be at least 1 minute", () -> new RoundNearest(-5));
    }

    @Test
    void theTotalIsTheSumOfThePrintedLines() {
        // Each line is 16.625, printed as 16.63. Rounding only the sum would give 33.25.
        InvoiceLine line = new InvoiceLine(website, Money.of("66.50"), Duration.ofMinutes(15));
        assertEquals(Money.of("16.63"), line.amount());
        assertEquals(Money.of("33.26"), new Invoice(studio, "Harbor Cafe", MARCH, List.of(line, line)).total());
        refused("An amount cannot be negative: -1", () -> Money.of("-1"));
    }

    @Test
    void namesAreUniqueInsideOneCompanyOnly() {
        refused("Mill City Web already has a member called ANA", () -> studio.hire("ANA", Role.MANAGER));
        refused("Mill City Web already has a project called website",
                () -> studio.startProject("website", "Book Nook", Money.of("50")));
        assertNotSame(ana, rival.hire("Ana", Role.EMPLOYEE));
        assertThrows(UnsupportedOperationException.class, () -> studio.members().clear());
    }

    private void at(String localTime) {
        now = LocalDateTime.parse(localTime).atZone(NEW_YORK).toInstant();
    }

    private TimeEntry work(Member member, Project project, String from, String to) {
        at(from);
        clock.clockIn(member, project);
        at(to);
        return clock.clockOut(member);
    }

    private TimeEntry approved(Member member, Project project, String from, String to) {
        TimeEntry entry = work(member, project, from, to);
        entry.approve(raj);
        return entry;
    }

    private static void refused(String message, Runnable action) {
        assertEquals(message, assertThrows(TimeTrackException.class, action::run).getMessage());
    }
}
