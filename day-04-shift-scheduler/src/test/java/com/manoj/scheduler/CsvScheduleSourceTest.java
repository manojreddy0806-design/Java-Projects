package com.manoj.scheduler;

import static java.time.DayOfWeek.*;
import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** Uses real files in a temporary folder. */
class CsvScheduleSourceTest {
    private static final LocalDate WEEK = LocalDate.of(2026, 3, 2);

    @TempDir private Path folder;

    @Test
    void readsStaff() throws Exception {
        write("staff.csv", "name,max_hours,days", "Ana,32,MON tue", "", "Mary-Jo O'Neil, 20, SUN");
        assertEquals(List.of(
                Employee.builder().name("Ana").maxHours(32).day(MONDAY).day(TUESDAY).build(),
                Employee.builder().name("Mary-Jo O'Neil").maxHours(20).day(SUNDAY).build()), source().employees());
    }

    @Test
    void givesShiftsTheirDateInTheChosenWeek() throws Exception {
        write("shifts.csv", "shift,day,start,end", "OPEN,MON,09:00,15:00", "NIGHT,SUN,22:00,02:00");
        assertEquals(List.of(
                new Shift("OPEN", WEEK.atTime(9, 0), WEEK.atTime(15, 0)),
                new Shift("NIGHT", WEEK.plusDays(6).atTime(22, 0), WEEK.plusDays(7).atTime(2, 0))), source().shifts(WEEK));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "Ana,32", "Ana,many,MON", "Ana,0,MON", "Ana,32,MONDAY", "Ana,32,",
            "../Ana,32,MON", "BEN,32,MON", "manager,32,MON"})
    void badStaffLinesAreRefusedWithTheirLineNumber(String line) throws Exception {
        write("staff.csv", "name,max_hours,days", "Ben,24,SAT", line);
        SchedulingException error = assertThrows(SchedulingException.class, () -> source().employees());
        assertTrue(error.getMessage().startsWith("staff.csv line 3: "), error.getMessage());
    }

    @ParameterizedTest
    @ValueSource(strings = {"LATE,MON,25:00,26:00", "LATE,MON,09:00,09:00", "OPEN,TUE,09:00,15:00", "LATE,MON,9,15:00"})
    void badShiftLinesAreRefusedWithTheirLineNumber(String line) throws Exception {
        write("shifts.csv", "shift,day,start,end", "OPEN,MON,09:00,15:00", line);
        SchedulingException error = assertThrows(SchedulingException.class, () -> source().shifts(WEEK));
        assertTrue(error.getMessage().startsWith("shifts.csv line 3: "), error.getMessage());
    }

    @Test
    void aFileWithoutItsHeaderIsRefused() throws Exception {
        write("staff.csv", "Ana,32,MON");
        assertThrows(SchedulingException.class, () -> source().employees());
    }

    @Test
    void publishingAgainReplacesTheMessages() throws Exception {
        write("staff.csv", "name,max_hours,days", "Ana,32,MON");
        write("shifts.csv", "shift,day,start,end", "OPEN,MON,09:00,15:00");
        assertEquals(0, publish());
        assertTrue(Files.readString(anasMessage()).contains("Total: 6h 0m"));

        write("shifts.csv", "shift,day,start,end");
        assertEquals(0, publish());
        assertTrue(Files.readString(anasMessage()).contains("no shifts"));
    }

    @Test
    void theExitCodeShowsWhenSomeoneWasNotReached() throws Exception {
        write("staff.csv", "name,max_hours,days", "Ana,32,MON");
        write("shifts.csv", "shift,day,start,end", "OPEN,MON,09:00,15:00");
        Files.createDirectories(anasMessage()); // a folder where her file should go
        assertEquals(1, publish());
    }

    private int publish() throws IOException {
        Clock clock = Clock.fixed(WEEK.minusDays(3).atStartOfDay().toInstant(ZoneOffset.UTC), ZoneOffset.UTC);
        String[] args = {"publish", folder.toString(), WEEK.toString(), folder.resolve("outbox").toString()};
        return App.run(args, clock);
    }

    private Path anasMessage() {
        return folder.resolve("outbox").resolve(WEEK.toString()).resolve("Ana.txt");
    }

    private CsvScheduleSource source() {
        return new CsvScheduleSource(folder);
    }

    private void write(String file, String... lines) throws IOException {
        Files.write(folder.resolve(file), List.of(lines));
    }
}
