package com.manoj.scheduler;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.DateTimeException;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Function;
import lombok.RequiredArgsConstructor;

/** Reads staff.csv and shifts.csv from one folder. The shifts repeat every week, so they have days and not dates. */
@RequiredArgsConstructor
public class CsvScheduleSource implements ScheduleSource {
    private static final String STAFF_HEADER = "name,max_hours,days";
    private static final String SHIFTS_HEADER = "shift,day,start,end";

    private final Path folder;

    @Override
    public List<Employee> employees() throws IOException {
        Set<String> names = new HashSet<>();
        names.add(key(ScheduleService.MANAGER)); // taken, because the manager gets messages too
        return read("staff.csv", STAFF_HEADER, fields -> {
            // Names become file names in the outbox, so only plain characters are allowed.
            String name = fields[0];
            if (!name.matches("\\p{L}[\\p{L} '-]*")) throw new SchedulingException("name not allowed: " + name);
            if (!names.add(key(name))) throw new SchedulingException("name already used: " + name);
            Employee.EmployeeBuilder employee = Employee.builder().name(name).maxHours(Integer.parseInt(fields[1]));
            for (String day : fields[2].split(" +")) employee.day(day(day));
            return employee.build();
        });
    }

    @Override
    public List<Shift> shifts(LocalDate weekStart) throws IOException {
        Set<String> names = new HashSet<>();
        return read("shifts.csv", SHIFTS_HEADER, fields -> {
            if (!names.add(key(fields[0]))) throw new SchedulingException("shift already used: " + fields[0]);
            LocalDate date = weekStart.with(TemporalAdjusters.nextOrSame(day(fields[1])));
            LocalTime start = LocalTime.parse(fields[2]);
            LocalTime end = LocalTime.parse(fields[3]);
            if (start.equals(end)) throw new SchedulingException("start and end are the same");
            // An end before the start means the shift runs past midnight.
            LocalDate endDate = end.isBefore(start) ? date.plusDays(1) : date;
            return new Shift(fields[0], date.atTime(start), endDate.atTime(end));
        });
    }

    /** Stops at the first bad line, because a plan made from half the staff would look right and be wrong. */
    private <T> List<T> read(String file, String header, Function<String[], T> parse) throws IOException {
        List<String> lines = Files.readAllLines(folder.resolve(file));
        if (lines.isEmpty() || !lines.get(0).strip().equals(header)) {
            throw new SchedulingException(file + " must start with: " + header);
        }
        int columns = header.split(",").length;
        List<T> rows = new ArrayList<>();
        for (int i = 1; i < lines.size(); i++) {
            if (lines.get(i).isBlank()) continue;
            String[] fields = lines.get(i).strip().split("\\s*,\\s*", -1);
            try {
                if (fields.length != columns) throw new SchedulingException("expected " + columns + " values");
                rows.add(parse.apply(fields));
            } catch (SchedulingException | NumberFormatException | DateTimeException e) {
                throw new SchedulingException(file + " line " + (i + 1) + ": " + e.getMessage());
            }
        }
        return rows;
    }

    /** Reads MON, TUE and so on. */
    private static DayOfWeek day(String text) {
        for (DayOfWeek day : DayOfWeek.values()) {
            if (day.name().substring(0, 3).equalsIgnoreCase(text)) return day;
        }
        throw new SchedulingException("expected a day like MON but got: " + text);
    }

    private static String key(String name) {
        return name.toLowerCase(Locale.ROOT);
    }
}
