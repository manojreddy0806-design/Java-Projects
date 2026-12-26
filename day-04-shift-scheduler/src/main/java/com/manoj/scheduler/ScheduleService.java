package com.manoj.scheduler;

import java.io.IOException;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import lombok.RequiredArgsConstructor;

/**
 * Loads a week, plans it and tells everyone. Everything it depends on is passed in, so tests can
 * replace the files, the messages and today's date. Lombok writes the constructor.
 */
@RequiredArgsConstructor
public class ScheduleService {
    static final String MANAGER = "Manager";

    /** notReached lists the people whose message could not be sent. */
    public record Published(Schedule schedule, List<String> notReached) {}

    private final ScheduleSource source;
    private final ShiftPlanner planner;
    private final Notifier notifier;
    private final Clock clock;

    /** Shows what the week would look like without telling anyone. */
    public Schedule preview(LocalDate weekStart) throws IOException {
        return plan(weekStart, source.employees());
    }

    /** Plans the week and tells everyone, including people with no shifts, so nobody is left guessing. */
    public Published publish(LocalDate weekStart) throws IOException {
        if (!weekStart.isAfter(LocalDate.now(clock))) {
            throw new SchedulingException("The week of " + weekStart + " has already started");
        }
        List<Employee> staff = source.employees();
        Schedule schedule = plan(weekStart, staff);

        List<String> notReached = new ArrayList<>();
        for (Employee employee : staff) {
            send(employee.getName(), weekStart, ScheduleText.forEmployee(schedule, employee), notReached);
        }
        // Last, so the manager also hears about anyone who was not reached.
        send(MANAGER, weekStart, ScheduleText.forManager(schedule, notReached), notReached);
        return new Published(schedule, List.copyOf(notReached));
    }

    private Schedule plan(LocalDate weekStart, List<Employee> staff) throws IOException {
        if (weekStart.getDayOfWeek() != DayOfWeek.MONDAY) {
            throw new SchedulingException("A week starts on a Monday, but " + weekStart + " is not one");
        }
        return planner.plan(weekStart, staff, source.shifts(weekStart));
    }

    /** One failed message must not stop the rest. */
    private void send(String to, LocalDate weekStart, String message, List<String> notReached) {
        try {
            notifier.send(to, weekStart, message);
        } catch (IOException e) {
            notReached.add(to);
        }
    }
}
