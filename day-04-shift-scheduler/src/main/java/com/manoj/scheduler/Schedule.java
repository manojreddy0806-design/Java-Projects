package com.manoj.scheduler;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import lombok.Builder;
import lombok.Singular;
import lombok.Value;

/** The plan for one week: who works each shift, and which shifts nobody can take. */
@Value
@Builder
public class Schedule {
    public record Assignment(Shift shift, Employee employee) {}

    /** reasons has one line per employee, such as "Ana: not available". */
    public record OpenShift(Shift shift, List<String> reasons) {}

    LocalDate weekStart;
    @Singular List<Assignment> assignments;
    @Singular List<OpenShift> openShifts;

    /** One person's shifts, earliest first. */
    public List<Shift> shiftsOf(Employee employee) {
        return assignments.stream()
                .filter(a -> a.employee().equals(employee))
                .map(Assignment::shift)
                .sorted(Comparator.comparing(Shift::start))
                .toList();
    }
}
