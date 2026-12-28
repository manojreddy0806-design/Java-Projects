package com.manoj.repairs;

import static com.manoj.repairs.Status.*;
import static org.junit.jupiter.api.Assertions.*;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.h2.jdbcx.JdbcConnectionPool;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Runs against a new in-memory H2 database for each test. */
class RepairDeskTest {
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-03-02T09:30:00Z"), ZoneOffset.UTC);

    private JdbcConnectionPool pool;
    private RepairDesk desk;

    @BeforeEach
    void openDatabase() throws Exception {
        pool = JdbcConnectionPool.create("jdbc:h2:mem:" + UUID.randomUUID() + ";DB_CLOSE_DELAY=-1", "sa", "");
        desk = new RepairDesk(pool, CLOCK);
        desk.createTables();
    }

    @AfterEach
    void closeDatabase() {
        pool.dispose();
    }

    @Test
    void savesATicketWithTheFirstLineOfItsHistory() throws Exception {
        int id = open("Ana", "iPhone 15");

        LocalDateTime now = LocalDateTime.of(2026, 3, 2, 9, 30);
        assertEquals(new Ticket(id, "Ana", "9785550142", "iPhone 15", "Cracked screen",
                new BigDecimal("89.50"), RECEIVED, now), desk.find(id).orElseThrow());
        assertEquals(List.of(new StatusChange(RECEIVED, "Phone taken in", now)), desk.history(id));
        assertEquals("Mar 2 2026, 09:30", desk.find(id).orElseThrow().opened());
    }

    @Test
    void createTablesKeepsWhatIsThere() throws Exception {
        int id = open("Ana", "iPhone 15");
        desk.createTables();
        assertTrue(desk.find(id).isPresent());
    }

    @Test
    void keepsEveryStepInOrder() throws Exception {
        int id = open("Ana", "iPhone 15");
        desk.move(id, RECEIVED, REPAIRING, "New screen ordered");
        desk.move(id, REPAIRING, READY, "");

        assertEquals(READY, desk.find(id).orElseThrow().status());
        assertEquals(List.of(RECEIVED, REPAIRING, READY),
                desk.history(id).stream().map(StatusChange::status).toList());
        assertEquals("New screen ordered", desk.history(id).get(1).note());
    }

    @Test
    void refusesAStepThatSkipsAhead() throws Exception {
        int id = open("Ana", "iPhone 15");
        assertThrows(RepairException.class, () -> desk.move(id, RECEIVED, COLLECTED, ""));
        assertEquals(RECEIVED, desk.find(id).orElseThrow().status());
    }

    @Test
    void whenEightPeopleMoveOneTicketOnlyOneSucceeds() throws Exception {
        int id = open("Ana", "iPhone 15");
        ExecutorService people = Executors.newFixedThreadPool(8);
        try {
            Callable<Boolean> press = () -> {
                try {
                    desk.move(id, RECEIVED, REPAIRING, "");
                    return true;
                } catch (RepairException e) {
                    return false;
                }
            };
            int moved = 0;
            for (Future<Boolean> result : people.invokeAll(Collections.nCopies(8, press))) {
                if (result.get()) moved++;
            }
            assertEquals(1, moved);
        } finally {
            people.shutdownNow();
        }
        assertEquals(2, desk.history(id).size());
    }

    @Test
    void searchLooksInCustomerPhoneAndDevice() throws Exception {
        int ana = open("Ana", "iPhone 15");
        int ben = open("Ben", "Pixel 9");

        assertEquals(List.of(ana), idsFound("ana"));
        assertEquals(List.of(ben), idsFound("PIXEL"));
        assertEquals(List.of(ana, ben), idsFound("555"));
        assertEquals(List.of(ana, ben), idsFound(""));
    }

    @Test
    void searchTextIsNeverReadAsSqlOrAsAPattern() throws Exception {
        open("Ana", "iPhone 15");
        int odd = open("100% Phones", "Pixel 9");

        assertEquals(List.of(), idsFound("' OR '1'='1"));
        assertEquals(List.of(odd), idsFound("%"));
        assertEquals(List.of(), idsFound("_"));
    }

    @Test
    void filtersAndCountsByStatus() throws Exception {
        int ana = open("Ana", "iPhone 15");
        int ben = open("Ben", "Pixel 9");
        desk.move(ben, RECEIVED, CANCELLED, "Too expensive");

        assertEquals(List.of(ana), desk.search(EnumSet.of(RECEIVED, READY), "").stream().map(Ticket::id).toList());
        assertEquals(1, desk.counts().get(RECEIVED));
        assertEquals(1, desk.counts().get(CANCELLED));
        assertEquals(0, desk.counts().get(READY));
    }

    @Test
    void theListStopsAtItsLimit() throws Exception {
        List<Integer> ids = new ArrayList<>();
        for (int i = 0; i < RepairDesk.LIST_LIMIT + 1; i++) ids.add(open("Ana", "iPhone 15"));
        assertEquals(ids.subList(0, RepairDesk.LIST_LIMIT), idsFound(""));
    }

    private int open(String customer, String device) throws Exception {
        return desk.open(new TicketForm(customer, "9785550142", device, "Cracked screen", "89.50"));
    }

    private List<Integer> idsFound(String text) throws Exception {
        return desk.search(EnumSet.allOf(Status.class), text).stream().map(Ticket::id).toList();
    }
}
