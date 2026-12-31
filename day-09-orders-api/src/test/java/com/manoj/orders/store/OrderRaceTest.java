package com.manoj.orders.store;

import static org.junit.jupiter.api.Assertions.*;

import com.manoj.orders.TestStore;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

/** Many requests at the same moment, against a real PostgreSQL. */
@SpringBootTest
@ActiveProfiles("test")
class OrderRaceTest {
    private static final int THREADS = 8;

    @Autowired
    private OrderService orders;
    private TestStore store;
    private final ExecutorService threads = Executors.newFixedThreadPool(THREADS);

    @BeforeEach
    void setUp(@Autowired JdbcTemplate sql) {
        store = new TestStore(sql);
        store.reset();
    }

    @AfterEach
    void stopThreads() {
        threads.shutdownNow();
    }

    @Test
    void neverSellsMoreThanIsInStock() throws Exception {
        List<Callable<Boolean>> requests = new ArrayList<>();
        for (int i = 0; i < 40; i++) {
            // Half of them name the case first, which would deadlock if locks were taken in that order.
            Map<String, Integer> items = new LinkedHashMap<>();
            items.put(i % 2 == 0 ? "IP15" : "CASE", 1);
            items.put(i % 2 == 0 ? "CASE" : "IP15", 1);
            NewOrder request = new NewOrder("web-" + i, "Ana Silva", "ana@example.com", items);
            requests.add(() -> {
                try {
                    return orders.place(request).isNew();
                } catch (ConflictException outOfStock) {
                    return false;
                }
            });
        }
        int placed = 0;
        for (Future<Boolean> result : threads.invokeAll(requests)) {
            if (result.get()) placed++;
        }
        assertEquals(10, placed);
        assertEquals(10, store.count("orders"));
        assertEquals(0, store.stock("IP15"));
        assertEquals(90, store.stock("CASE"));
    }

    @Test
    void sameOrderSentEightTimesAtOnceIsPlacedOnce() throws Exception {
        NewOrder request = new NewOrder("web-1", "Ana Silva", "ana@example.com", Map.of("IP15", 2));
        CyclicBarrier together = new CyclicBarrier(THREADS);
        List<Callable<OrderService.Placed>> requests = new ArrayList<>();
        for (int i = 0; i < THREADS; i++) {
            requests.add(() -> {
                together.await(10, TimeUnit.SECONDS);
                return orders.place(request);
            });
        }
        int made = 0;
        Set<Long> ids = new HashSet<>();
        for (Future<OrderService.Placed> result : threads.invokeAll(requests)) {
            if (result.get().isNew()) made++;
            ids.add(result.get().order().getId());
        }
        assertEquals(1, made);
        assertEquals(1, ids.size());
        assertEquals(8, store.stock("IP15"));
    }

    @Test
    void anOrderIsShippedOrCancelledButNeverBoth() throws Exception {
        for (int round = 0; round < 20; round++) {
            store.reset();
            long id = orders.place(new NewOrder("web-1", "Ana Silva", "ana@example.com", Map.of("IP15", 1)))
                    .order().getId();
            orders.changeStatus(id, OrderStatus.PACKED);

            CyclicBarrier together = new CyclicBarrier(2);
            Future<Boolean> shipped = threads.submit(() -> change(id, OrderStatus.SHIPPED, together));
            Future<Boolean> cancelled = threads.submit(() -> change(id, OrderStatus.CANCELLED, together));

            assertTrue(shipped.get() ^ cancelled.get(), "exactly one of the two should win");
            assertEquals(cancelled.get() ? 10 : 9, store.stock("IP15"));
            assertEquals(cancelled.get() ? OrderStatus.CANCELLED : OrderStatus.SHIPPED, orders.find(id).getStatus());
        }
    }

    private boolean change(long id, OrderStatus next, CyclicBarrier together) throws Exception {
        together.await(10, TimeUnit.SECONDS);
        try {
            orders.changeStatus(id, next);
            return true;
        } catch (ConflictException | OptimisticLockingFailureException lost) {
            return false;
        }
    }
}
