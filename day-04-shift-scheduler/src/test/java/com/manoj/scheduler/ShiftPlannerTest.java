package com.manoj.scheduler;

import static java.time.DayOfWeek.*;
import static org.junit.jupiter.api.Assertions.*;

import com.manoj.scheduler.Schedule.Assignment;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** The planner needs no mocks: the same staff and shifts always give the same plan. */
class ShiftPlannerTest {
    private static final LocalDate WEEK = LocalDate.of(2026, 3, 2);

    private final ShiftPlanner planner = new ShiftPlanner();

    @Test
    void sharesWorkWithWhoeverHasTheFewestHours() {
        Employee ana = Employee.builder().name("Ana").maxHours(40).day(MONDAY).day(TUESDAY).build();
        Employee ben = Employee.builder().name("Ben").maxHours(40).day(MONDAY).day(TUESDAY).build();
        Shift monday = shift("MON", MONDAY, 9, 8);
        Shift tuesday = shift("TUE", TUESDAY, 9, 8);

        Schedule schedule = planner.plan(WEEK, List.of(ben, ana), List.of(tuesday, monday));

        assertEquals(List.of(monday), schedule.shiftsOf(ana)); // a tie, so the first name goes first
        assertEquals(List.of(tuesday), schedule.shiftsOf(ben));
    }

    @Test
    void fillsTheShiftWithTheFewestPeopleFirst() {
        Employee ana = Employee.builder().name("Ana").maxHours(8).day(MONDAY).day(SUNDAY).build();
        Employee ben = Employee.builder().name("Ben").maxHours(8).day(MONDAY).build();
        Shift monday = shift("MON", MONDAY, 9, 8);
        Shift sunday = shift("SUN", SUNDAY, 9, 8);

        Schedule schedule = planner.plan(WEEK, List.of(ana, ben), List.of(monday, sunday));

        // In date order Ana would use up her hours on Monday, and nobody could work Sunday.
        assertEquals(List.of(sunday), schedule.shiftsOf(ana));
        assertEquals(List.of(monday), schedule.shiftsOf(ben));
        assertTrue(schedule.getOpenShifts().isEmpty());
    }

    @Test
    void anOpenShiftSaysWhyEachPersonWasRuledOut() {
        Employee ana = Employee.builder().name("Ana").maxHours(4).day(MONDAY).build();
        Employee ben = Employee.builder().name("Ben").maxHours(40).day(FRIDAY).build();

        Schedule schedule = planner.plan(WEEK, List.of(ana, ben), List.of(shift("MON", MONDAY, 9, 8)));

        assertTrue(schedule.getAssignments().isEmpty());
        assertEquals(List.of("Ana: would go over 4 hours", "Ben: not available"),
                schedule.getOpenShifts().get(0).reasons());
    }

    /** Ana already works Monday 09:00 to 17:00, and has 12 hours in total. */
    @ParameterizedTest
    @CsvSource(nullValues = "allowed", value = {
            "MONDAY,    16, 4, already on FIRST",
            "MONDAY,    10, 2, already on FIRST",
            "MONDAY,    17, 4, needs 10 hours of rest around FIRST",
            "TUESDAY,    2, 4, needs 10 hours of rest around FIRST",
            "TUESDAY,    3, 4, allowed",
            "TUESDAY,    3, 5, would go over 12 hours",
            "WEDNESDAY,  9, 4, not available"})
    void checksEveryRule(DayOfWeek day, int startHour, int hours, String expected) {
        Employee ana = Employee.builder().name("Ana").maxHours(12).day(MONDAY).day(TUESDAY).build();
        List<Shift> alreadyGiven = List.of(shift("FIRST", MONDAY, 9, 8));

        assertEquals(expected, ShiftPlanner.whyNot(ana, alreadyGiven, shift("NEW", day, startHour, hours)).orElse(null));
    }

    @Test
    void restIsCheckedBeforeAnEarlierShiftToo() {
        Employee ana = Employee.builder().name("Ana").maxHours(40).day(MONDAY).day(TUESDAY).build();
        List<Shift> tuesdayMorning = List.of(shift("TUE", TUESDAY, 6, 4));

        assertTrue(ShiftPlanner.whyNot(ana, tuesdayMorning, shift("LATE", MONDAY, 15, 6)).isPresent()); // 9 hours
        assertTrue(ShiftPlanner.whyNot(ana, tuesdayMorning, shift("LATE", MONDAY, 14, 6)).isEmpty()); // 10 hours
    }

    /** Made-up weeks of every shape. The rules are checked again here without using the planner's own code. */
    @Test
    void noRandomWeekBreaksARule() {
        for (int seed = 0; seed < 500; seed++) {
            Random random = new Random(seed);
            List<Employee> staff = new ArrayList<>();
            for (int i = 0; i < 5; i++) {
                Employee.EmployeeBuilder employee = Employee.builder().name("E" + i).maxHours(8 + random.nextInt(33));
                for (DayOfWeek day : DayOfWeek.values()) if (random.nextBoolean()) employee.day(day);
                staff.add(employee.build());
            }
            List<Shift> shifts = new ArrayList<>();
            for (int i = 0; i < 20; i++) {
                shifts.add(shift("S" + i, DayOfWeek.of(1 + random.nextInt(7)), random.nextInt(24), 3 + random.nextInt(8)));
            }

            Schedule schedule = planner.plan(WEEK, staff, shifts);

            List<Shift> planned = new ArrayList<>(schedule.getAssignments().stream().map(Assignment::shift).toList());
            schedule.getOpenShifts().forEach(open -> planned.add(open.shift()));
            planned.sort((a, b) -> a.name().compareTo(b.name()));
            shifts.sort((a, b) -> a.name().compareTo(b.name()));
            assertEquals(shifts, planned, "every shift is filled once or open once, seed " + seed);
            for (Employee employee : staff) assertFollowsRules(employee, schedule.shiftsOf(employee), seed);
        }
    }

    private static void assertFollowsRules(Employee employee, List<Shift> shifts, int seed) {
        long minutes = 0;
        for (int i = 0; i < shifts.size(); i++) {
            Shift shift = shifts.get(i);
            minutes += Duration.between(shift.start(), shift.end()).toMinutes();
            assertTrue(employee.getDays().contains(shift.start().getDayOfWeek()), "wrong day, seed " + seed);
            if (i > 0) {
                assertFalse(shifts.get(i - 1).end().plusHours(10).isAfter(shift.start()), "too little rest, seed " + seed);
            }
        }
        assertTrue(minutes <= employee.getMaxHours() * 60L, "too many hours, seed " + seed);
    }

    private static Shift shift(String name, DayOfWeek day, int startHour, int hours) {
        var start = WEEK.plusDays(day.getValue() - 1).atTime(startHour, 0);
        return new Shift(name, start, start.plusHours(hours));
    }
}
