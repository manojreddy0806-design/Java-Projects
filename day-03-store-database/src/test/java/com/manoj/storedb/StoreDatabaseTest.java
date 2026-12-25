package com.manoj.storedb;

import static org.junit.jupiter.api.Assertions.*;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import javax.sql.DataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

/** Runs against a real MySQL server. Start it first with: docker compose up -d --wait */
@Timeout(value = 120, unit = TimeUnit.SECONDS)
class StoreDatabaseTest {
    private static final LocalDateTime NOON = LocalDateTime.of(2026, 1, 15, 12, 0);
    private static final YearMonth JANUARY = YearMonth.of(2026, 1);

    private DataSource dataSource;
    private StoreDatabase database;

    @BeforeEach
    void startWithEmptyTables() throws Exception {
        dataSource = TestDatabase.empty();
        database = new StoreDatabase(dataSource);
        database.addStore("Lowell");
        database.addStore("Boston");
        database.addProduct("IP15", "iPhone 15", new BigDecimal("799.99"));
        database.addProduct("CASE", "Phone case", new BigDecimal("19.99"));
    }

    @Test
    void sellingTakesItemsOutOfThatStoresStock() throws Exception {
        database.receive("Lowell", "IP15", 3);
        database.receive("Lowell", "IP15", 2);
        database.receive("Boston", "IP15", 7);
        database.sell("Lowell", Map.of("IP15", 4), NOON);
        assertEquals(1, database.stock("Lowell", "IP15"));
        assertEquals(7, database.stock("Boston", "IP15"));
    }

    @Test
    void aSaleThatCannotBeFilledChangesNothing() throws Exception {
        database.receive("Lowell", "CASE", 5);
        database.receive("Lowell", "IP15", 1);
        // CASE is taken out of stock first, then IP15 fails, so CASE has to be put back.
        StoreException error = assertThrows(StoreException.class,
                () -> database.sell("Lowell", Map.of("CASE", 2, "IP15", 2), NOON));
        assertEquals("Not enough IP15 in stock", error.getMessage());
        assertEquals(5, database.stock("Lowell", "CASE"));
        assertEquals(1, database.stock("Lowell", "IP15"));
        assertEquals(0, count("sales"));
        assertEquals(0, count("sale_items"));
    }

    @Test
    void sellingAtTheSameTimeNeverOversellsOrDeadlocks() throws Exception {
        database.receive("Lowell", "IP15", 50);
        database.receive("Lowell", "CASE", 500);
        ExecutorService pool = Executors.newFixedThreadPool(8);
        try {
            List<Callable<Boolean>> sales = new ArrayList<>();
            for (int i = 0; i < 200; i++) {
                // Half the sales list the products the other way round, which would deadlock if sell() did not sort them.
                Map<String, Integer> items = new LinkedHashMap<>();
                items.put(i % 2 == 0 ? "IP15" : "CASE", 1);
                items.put(i % 2 == 0 ? "CASE" : "IP15", 1);
                sales.add(() -> trySelling(items));
            }
            int sold = 0;
            for (Future<Boolean> result : pool.invokeAll(sales)) if (result.get()) sold++;
            assertEquals(50, sold);
        } finally {
            pool.shutdownNow();
        }
        assertEquals(0, database.stock("Lowell", "IP15"));
        assertEquals(450, database.stock("Lowell", "CASE"));
        assertEquals(50, count("sales"));
    }

    @Test
    void theReportCoversExactlyOneMonthOfOneStore() throws Exception {
        for (String store : List.of("Lowell", "Boston")) {
            database.receive(store, "IP15", 10);
            database.receive(store, "CASE", 10);
        }
        database.sell("Lowell", Map.of("CASE", 3), LocalDateTime.of(2026, 1, 1, 0, 0));
        database.sell("Lowell", Map.of("IP15", 1, "CASE", 1), LocalDateTime.of(2026, 1, 31, 23, 59, 59));
        database.sell("Lowell", Map.of("IP15", 5), LocalDateTime.of(2025, 12, 31, 23, 59, 59));
        database.sell("Lowell", Map.of("IP15", 2), LocalDateTime.of(2026, 2, 1, 0, 0));
        database.sell("Boston", Map.of("IP15", 4), NOON);
        assertEquals(List.of(
                new ProductSales("IP15", 1, new BigDecimal("799.99")),
                new ProductSales("CASE", 4, new BigDecimal("79.96"))), database.monthlyReport("Lowell", JANUARY));
    }

    @Test
    void oldSalesKeepThePriceTheyWereSoldAt() throws Exception {
        database.receive("Lowell", "IP15", 1);
        database.sell("Lowell", Map.of("IP15", 1), NOON);
        try (Connection connection = dataSource.getConnection(); Statement statement = connection.createStatement()) {
            statement.executeUpdate("UPDATE products SET price = 599.99 WHERE sku = 'IP15'");
        }
        assertEquals(new BigDecimal("799.99"), database.monthlyReport("Lowell", JANUARY).get(0).revenue());
    }

    @Test
    void badInputIsRefused() throws Exception {
        database.receive("Lowell", "IP15", 5);
        assertThrows(StoreException.class, () -> database.receive("Lowell", "IP15", 0));
        assertThrows(StoreException.class, () -> database.receive("Nowhere", "IP15", 1));
        assertThrows(StoreException.class, () -> database.sell("Lowell", Map.of("NOPE", 1), NOON));
        assertThrows(StoreException.class, () -> database.sell("Lowell", Map.of("IP15", -1), NOON));
        assertThrows(StoreException.class, () -> database.sell("Lowell", Map.of(), NOON));
        assertEquals(5, database.stock("Lowell", "IP15"));
        assertEquals(0, count("sales"));
    }

    @Test
    void sqlTypedAsAStoreNameIsOnlyAName() {
        StoreException error = assertThrows(StoreException.class, () -> database.stock("x' OR '1'='1", "IP15"));
        assertEquals("Unknown store: x' OR '1'='1", error.getMessage());
    }

    @Test
    void creatingTheTablesAgainKeepsTheData() throws Exception {
        database.receive("Lowell", "IP15", 5);
        database.createTables();
        assertEquals(5, database.stock("Lowell", "IP15"));
    }

    private boolean trySelling(Map<String, Integer> items) throws SQLException {
        try {
            database.sell("Lowell", items, NOON);
            return true;
        } catch (StoreException outOfStock) {
            return false;
        }
    }

    private int count(String table) throws SQLException {
        try (Connection connection = dataSource.getConnection();
             Statement statement = connection.createStatement();
             ResultSet row = statement.executeQuery("SELECT COUNT(*) FROM " + table)) {
            row.next();
            return row.getInt(1);
        }
    }
}
