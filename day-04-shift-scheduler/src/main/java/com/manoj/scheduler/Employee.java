package com.manoj.scheduler;

import java.time.DayOfWeek;
import java.util.Set;
import lombok.Builder;
import lombok.NonNull;
import lombok.Singular;
import lombok.Value;

/** Someone who can be given shifts. Lombok writes the getters, equals, hashCode, toString and builder. */
@Value
@Builder
public class Employee {
    String name;
    int maxHours;
    @Singular Set<DayOfWeek> days;

    // Written by hand so an employee with impossible hours can never be built.
    private Employee(@NonNull String name, int maxHours, @NonNull Set<DayOfWeek> days) {
        if (maxHours <= 0) throw new SchedulingException("Hours must be more than 0 for " + name);
        this.name = name;
        this.maxHours = maxHours;
        this.days = days;
    }

    public boolean worksOn(DayOfWeek day) {
        return days.contains(day);
    }
}
