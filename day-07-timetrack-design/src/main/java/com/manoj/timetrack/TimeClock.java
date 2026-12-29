package com.manoj.timetrack;

import java.time.InstantSource;

/** Clocks people in and out. The time is passed in, so tests and the demo can choose it. */
public class TimeClock {
    private final TimeBook book;
    private final InstantSource time;

    public TimeClock(TimeBook book, InstantSource time) {
        this.book = book;
        this.time = time;
    }

    public TimeEntry clockIn(Member member, Project project) {
        book.running(member).ifPresent(e -> {
            throw new TimeTrackException(member.name() + " is already clocked in on " + e.project().name());
        });
        TimeEntry entry = new TimeEntry(member, project, time.instant());
        book.add(entry);
        return entry;
    }

    public TimeEntry clockOut(Member member) {
        TimeEntry entry = book.running(member)
                .orElseThrow(() -> new TimeTrackException(member.name() + " is not clocked in"));
        entry.finish(time.instant());
        return entry;
    }
}
