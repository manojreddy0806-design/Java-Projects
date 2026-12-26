package com.manoj.scheduler;

import static java.time.DayOfWeek.MONDAY;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/** Mocks stand in for the files and the messages. The planner is real, because it only calculates. */
@ExtendWith(MockitoExtension.class)
class ScheduleServiceTest {
    private static final LocalDate WEEK = LocalDate.of(2026, 3, 2);
    private static final Employee ANA = Employee.builder().name("Ana").maxHours(8).day(MONDAY).build();
    private static final Employee BEN = Employee.builder().name("Ben").maxHours(8).build(); // no days
    private static final Shift OPEN = new Shift("OPEN", WEEK.atTime(9, 0), WEEK.atTime(15, 30));

    @Mock private ScheduleSource source;
    @Mock private Notifier notifier;
    @Captor private ArgumentCaptor<String> message;

    private ScheduleService service;

    @BeforeEach
    void todayIsTheSundayBefore() {
        service = serviceOn(WEEK.minusDays(1));
    }

    @Test
    void tellsEachPersonTheirShiftsAndThenTheManager() throws Exception {
        when(source.employees()).thenReturn(List.of(ANA, BEN));
        when(source.shifts(WEEK)).thenReturn(List.of(OPEN));

        ScheduleService.Published result = service.publish(WEEK);

        InOrder order = inOrder(notifier);
        order.verify(notifier).send(eq("Ana"), eq(WEEK), message.capture());
        order.verify(notifier).send(eq("Ben"), eq(WEEK), contains("no shifts"));
        order.verify(notifier).send(eq("Manager"), eq(WEEK), contains("Open shifts: 0"));
        verifyNoMoreInteractions(notifier);
        assertEquals("""
                Hi Ana, your shifts for the week of 2026-03-02:
                Mon 2 Mar 09:00-15:30    OPEN
                Total: 6h 30m
                """, message.getValue());
        assertTrue(result.notReached().isEmpty());
    }

    @Test
    void oneFailedMessageDoesNotStopTheRest() throws Exception {
        when(source.employees()).thenReturn(List.of(ANA, BEN));
        when(source.shifts(WEEK)).thenReturn(List.of(OPEN));
        doThrow(new IOException("mailbox full")).when(notifier).send(eq("Ana"), any(), any());

        ScheduleService.Published result = service.publish(WEEK);

        verify(notifier).send(eq("Ben"), eq(WEEK), any());
        verify(notifier).send(eq("Manager"), eq(WEEK), contains("Could not reach: Ana"));
        assertEquals(List.of("Ana"), result.notReached());
    }

    @Test
    void aWeekThatHasStartedIsNotPublished() {
        assertThrows(SchedulingException.class, () -> serviceOn(WEEK).publish(WEEK));
        verifyNoInteractions(source, notifier);
    }

    @Test
    void previewTellsNobody() throws Exception {
        when(source.employees()).thenReturn(List.of(ANA));
        when(source.shifts(WEEK)).thenReturn(List.of(OPEN));

        assertEquals(List.of(OPEN), service.preview(WEEK).shiftsOf(ANA));
        verifyNoInteractions(notifier);
    }

    @Test
    void aWeekMustStartOnMonday() {
        assertThrows(SchedulingException.class, () -> service.publish(WEEK.plusDays(1)));
        verifyNoInteractions(notifier);
    }

    @Test
    void nobodyIsToldWhenTheShiftsCannotBeRead() throws Exception {
        when(source.employees()).thenReturn(List.of(ANA));
        when(source.shifts(WEEK)).thenThrow(new IOException("no such file"));

        assertThrows(IOException.class, () -> service.publish(WEEK));
        verifyNoInteractions(notifier);
    }

    private ScheduleService serviceOn(LocalDate today) {
        Clock clock = Clock.fixed(today.atTime(12, 0).toInstant(ZoneOffset.UTC), ZoneOffset.UTC);
        return new ScheduleService(source, new ShiftPlanner(), notifier, clock);
    }
}
