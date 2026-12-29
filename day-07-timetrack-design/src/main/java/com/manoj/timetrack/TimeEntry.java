package com.manoj.timetrack;

import java.time.Duration;
import java.time.Instant;
import java.time.YearMonth;

/**
 * One stretch of work by one member on one project. It guards its own status: each step checks that the
 * step before it was done, so no caller can skip one.
 */
public class TimeEntry {
    private final Member member;
    private final Project project;
    private final Money rate;
    private final Instant start;
    private Instant end;
    private Member approvedBy;
    private EntryStatus status = EntryStatus.RUNNING;

    TimeEntry(Member member, Project project, Instant start) {
        if (member.company() != project.company()) {
            throw new TimeTrackException(member.name() + " cannot work on a project of another company");
        }
        this.member = member;
        this.project = project;
        this.rate = project.hourlyRate();
        this.start = start;
    }

    void finish(Instant at) {
        requireStatus(EntryStatus.RUNNING);
        if (at.isBefore(start)) throw new TimeTrackException("Time cannot end before it starts");
        end = at;
        status = EntryStatus.FINISHED;
    }

    public void approve(Member manager) {
        requireStatus(EntryStatus.FINISHED);
        if (!manager.manages(member.company())) {
            throw new TimeTrackException(manager.name() + " is not a manager of " + member.company().name());
        }
        if (manager == member) throw new TimeTrackException("Nobody can approve their own time");
        approvedBy = manager;
        status = EntryStatus.APPROVED;
    }

    void markBilled() {
        requireStatus(EntryStatus.APPROVED);
        status = EntryStatus.BILLED;
    }

    /** The time a client pays for, rounded the way this company does it. */
    public Duration billableTime() {
        if (end == null) throw new TimeTrackException(member.name() + " is still clocked in");
        return project.company().rounding().round(Duration.between(start, end));
    }

    /** Time past midnight belongs to the month it started in, on the company's own calendar. */
    public YearMonth month() {
        return YearMonth.from(start.atZone(project.company().zone()));
    }

    private void requireStatus(EntryStatus needed) {
        if (status != needed) {
            throw new TimeTrackException("This time entry is " + status + ", but it must be " + needed);
        }
    }

    public Member member() {
        return member;
    }

    public Project project() {
        return project;
    }

    public Money rate() {
        return rate;
    }

    public Instant start() {
        return start;
    }

    /** Null while the member is still clocked in. */
    public Instant end() {
        return end;
    }

    /** Null until a manager approves the entry. */
    public Member approvedBy() {
        return approvedBy;
    }

    public EntryStatus status() {
        return status;
    }
}
