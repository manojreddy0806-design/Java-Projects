package com.manoj.scheduler;

import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalDateTime;

/** One block of work for one person. It may end on the next day. */
public record Shift(String name, LocalDateTime start, LocalDateTime end) {

    public Shift {
        if (!end.isAfter(start)) throw new SchedulingException("Shift " + name + " must end after it starts");
    }

    public Duration length() {
        return Duration.between(start, end);
    }

    /** An overnight shift belongs to the day it starts. */
    public DayOfWeek day() {
        return start.getDayOfWeek();
    }

    /** Free time between two shifts, in either order. Negative when they overlap. */
    public Duration gapTo(Shift other) {
        return start.isBefore(other.start)
                ? Duration.between(end, other.start)
                : Duration.between(other.end, start);
    }
}
