package com.manoj.scheduler;

import com.manoj.scheduler.Schedule.Assignment;
import com.manoj.scheduler.Schedule.OpenShift;
import java.time.Duration;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/** Turns a schedule into the text people read. */
class ScheduleText {
    private static final DateTimeFormatter DAY_AND_TIME = DateTimeFormatter.ofPattern("EEE d MMM HH:mm", Locale.ENGLISH);
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");

    private ScheduleText() {}

    /** The whole week, then each open shift with the reason every person was ruled out. */
    static String table(Schedule schedule) {
        StringBuilder out = new StringBuilder("Week of " + schedule.getWeekStart() + "\n");
        schedule.getAssignments().stream()
                .sorted(Comparator.comparing((Assignment a) -> a.shift().start()).thenComparing(a -> a.shift().name()))
                .forEach(a -> out.append("%-24s %-14s %s\n".formatted(when(a.shift()), a.shift().name(), a.employee().getName())));
        out.append("Open shifts: ").append(schedule.getOpenShifts().size()).append("\n");
        for (OpenShift open : schedule.getOpenShifts()) {
            out.append("%-24s %s\n".formatted(when(open.shift()), open.shift().name()));
            for (String reason : open.reasons()) out.append("  ").append(reason).append("\n");
        }
        return out.toString();
    }

    static String forEmployee(Schedule schedule, Employee employee) {
        List<Shift> shifts = schedule.shiftsOf(employee);
        if (shifts.isEmpty()) {
            return "Hi " + employee.getName() + ", you have no shifts in the week of " + schedule.getWeekStart() + ".\n";
        }
        StringBuilder out = new StringBuilder("Hi " + employee.getName() + ", your shifts for the week of "
                + schedule.getWeekStart() + ":\n");
        for (Shift shift : shifts) out.append("%-24s %s\n".formatted(when(shift), shift.name()));
        return out.append("Total: ").append(hoursAndMinutes(ShiftPlanner.hours(shifts))).append("\n").toString();
    }

    static String forManager(Schedule schedule, List<String> notReached) {
        String missed = notReached.isEmpty() ? "" : "Could not reach: " + String.join(", ", notReached) + "\n";
        return table(schedule) + missed;
    }

    private static String when(Shift shift) {
        return DAY_AND_TIME.format(shift.start()) + "-" + TIME.format(shift.end());
    }

    private static String hoursAndMinutes(Duration time) {
        return time.toHours() + "h " + time.toMinutesPart() + "m";
    }
}
