package com.manoj.repairs;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class StatusTest {
    @Test
    void aFinishedTicketCannotMove() {
        assertEquals(List.of(), Status.COLLECTED.next());
        assertEquals(List.of(), Status.CANCELLED.next());
        assertFalse(Status.COLLECTED.isOpen());
        assertTrue(Status.READY.isOpen());
    }

    @Test
    void aPhoneIsNotCollectedBeforeItIsReady() {
        for (Status status : Status.values()) {
            assertEquals(status == Status.READY, status.next().contains(Status.COLLECTED), status.name());
        }
    }

    @Test
    void everyStatusCanBeReachedFromReceived() {
        Set<Status> reached = EnumSet.of(Status.RECEIVED);
        Deque<Status> toVisit = new ArrayDeque<>(reached);
        while (!toVisit.isEmpty()) {
            for (Status next : toVisit.pop().next()) {
                if (reached.add(next)) toVisit.push(next);
            }
        }
        assertEquals(EnumSet.allOf(Status.class), reached);
    }
}
