package com.manoj.timetrack;

import java.time.Duration;

/** All the time on one project at one rate. The amount is worked out, never typed in. */
public record InvoiceLine(Project project, Money rate, Duration time) {

    public Money amount() {
        return rate.forTime(time);
    }
}
