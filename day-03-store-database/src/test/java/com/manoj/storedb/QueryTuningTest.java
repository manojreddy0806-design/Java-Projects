package com.manoj.storedb;

import static org.junit.jupiter.api.Assertions.*;

import java.time.YearMonth;
import java.util.List;
import javax.sql.DataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Checks MySQL's own plan and row counts, so losing the index or the date range fails the build. */
class QueryTuningTest {
    private static final int SALES = 10_000;
    private DataSource dataSource;

    @BeforeEach
    void loadSales() throws Exception {
        dataSource = TestDatabase.empty();
        new DemoData(dataSource).load(SALES);
    }

    @Test
    void eachStepReadsFewerRowsForTheSameAnswer() throws Exception {
        List<QueryTuning.Result> results = new QueryTuning(dataSource).compare("Lowell", YearMonth.of(2026, 3));
        QueryTuning.Result noIndex = results.get(0);
        QueryTuning.Result function = results.get(1);
        QueryTuning.Result range = results.get(2);

        assertEquals("ALL", noIndex.plan());
        assertEquals("ref", function.plan());
        assertEquals("range", range.plan());
        assertNull(noIndex.index());
        assertEquals("idx_sales_store_time", function.index());
        assertEquals("idx_sales_store_time", range.index());

        assertTrue(range.sales() > 0);
        assertEquals(range.sales(), noIndex.sales());
        assertEquals(range.sales(), function.sales());

        assertTrue(noIndex.rowsRead() >= SALES, "should read the whole table: " + noIndex);
        assertTrue(function.rowsRead() < noIndex.rowsRead() / 3, "should read one store: " + function);
        assertTrue(range.rowsRead() <= range.sales() + 1, "should read only the month it needs: " + range);
    }

    @Test
    void demoDataIsNotLoadedTwice() {
        assertThrows(StoreException.class, () -> new DemoData(dataSource).load(10));
    }

    @Test
    void commandsWorkFromEndToEnd() throws Exception {
        assertEquals("IP15 in stock: 25", App.run(dataSource, "receive", "Lowell", "IP15", "5"));
        assertEquals("Saved sale " + (SALES + 1), App.run(dataSource, "sell", "Lowell", "IP15=1", "ip15=2", "CASE=1"));
        assertEquals("IP15 in stock: 22", App.run(dataSource, "stock", "Lowell", "IP15"));
        assertTrue(App.run(dataSource, "report", "Lowell", "2026-03").contains("CHARGER"));
        assertThrows(IllegalArgumentException.class, () -> App.run(dataSource, "sell", "Lowell", "IP15"));
        assertThrows(IllegalArgumentException.class, () -> App.run(dataSource));
    }
}
