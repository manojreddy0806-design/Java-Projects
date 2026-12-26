package com.manoj.scheduler;

import com.manoj.scheduler.Schedule.Assignment;
import com.manoj.scheduler.Schedule.OpenShift;
import java.time.Duration;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Decides who works each shift. It only calculates: no files, no clock, no messages. */
public class ShiftPlanner {
    static final Duration MIN_REST = Duration.ofHours(10);

    /**
     * Fills the shifts that the fewest people can work first, while those people still have hours left.
     * Each shift goes to whoever has the fewest hours so far, so work is spread out.
     */
    public Schedule plan(LocalDate weekStart, List<Employee> staff, List<Shift> shifts) {
        Map<Employee, List<Shift>> given = new LinkedHashMap<>();
        staff.stream().sorted(Comparator.comparing(Employee::getName)).forEach(e -> given.put(e, new ArrayList<>()));

        List<Shift> hardestFirst = shifts.stream()
                .sorted(Comparator.comparingLong((Shift s) -> staff.stream().filter(e -> e.worksOn(s.day())).count())
                        .thenComparing(Shift::start)
                        .thenComparing(Shift::name))
                .toList();

        Schedule.ScheduleBuilder schedule = Schedule.builder().weekStart(weekStart);
        List<Shift> open = new ArrayList<>();
        for (Shift shift : hardestFirst) {
            // min keeps the first of equals, and staff are in name order, so ties always end the same way.
            Optional<Employee> choice = given.keySet().stream()
                    .filter(e -> whyNot(e, given.get(e), shift).isEmpty())
                    .min(Comparator.comparing(e -> hours(given.get(e))));
            if (choice.isPresent()) {
                given.get(choice.get()).add(shift);
                schedule.assignment(new Assignment(shift, choice.get()));
            } else {
                open.add(shift);
            }
        }
        // Reasons are worked out last, so they match the finished plan and not a half-filled one.
        for (Shift shift : open) {
            List<String> reasons = given.keySet().stream()
                    .map(e -> e.getName() + ": " + whyNot(e, given.get(e), shift).orElseThrow())
                    .toList();
            schedule.openShift(new OpenShift(shift, reasons));
        }
        return schedule.build();
    }

    /** The first rule that stops this person working the shift, or empty if they can. */
    static Optional<String> whyNot(Employee employee, List<Shift> alreadyGiven, Shift shift) {
        if (!employee.worksOn(shift.day())) return Optional.of("not available");
        for (Shift other : alreadyGiven) {
            Duration gap = shift.gapTo(other);
            if (gap.isNegative()) return Optional.of("already on " + other.name());
            if (gap.compareTo(MIN_REST) < 0) {
                return Optional.of("needs " + MIN_REST.toHours() + " hours of rest around " + other.name());
            }
        }
        if (hours(alreadyGiven).plus(shift.length()).compareTo(Duration.ofHours(employee.getMaxHours())) > 0) {
            return Optional.of("would go over " + employee.getMaxHours() + " hours");
        }
        return Optional.empty();
    }

    static Duration hours(List<Shift> shifts) {
        return shifts.stream().map(Shift::length).reduce(Duration.ZERO, Duration::plus);
    }
}
