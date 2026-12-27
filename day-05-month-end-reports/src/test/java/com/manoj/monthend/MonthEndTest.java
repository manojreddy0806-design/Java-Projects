package com.manoj.monthend;

import static org.junit.jupiter.api.Assertions.*;

import com.zaxxer.hikari.HikariDataSource;
import java.math.BigDecimal;
import java.sql.CallableStatement;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.function.Executable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** Runs against a real Oracle server. Start it first with: docker compose up -d --wait */
@Timeout(value = 120, unit = TimeUnit.SECONDS)
class MonthEndTest {
    private static final YearMonth JANUARY = YearMonth.of(2026, 1);
    private static final YearMonth FEBRUARY = YearMonth.of(2026, 2);
    private static final LocalDateTime MID_JANUARY = LocalDateTime.of(2026, 1, 15, 12, 0);

    private static HikariDataSource dataSource;
    private static MonthEnd monthEnd;

    @BeforeAll
    static void install() throws Exception {
        dataSource = TestDatabase.connect();
        TestDatabase.dropTables(dataSource);
        monthEnd = new MonthEnd(dataSource);
        monthEnd.install();
    }

    @AfterAll
    static void disconnect() { dataSource.close(); }

    @BeforeEach
    void startWithTwoStores() throws Exception {
        TestDatabase.deleteRows(dataSource);
        sql("INSERT INTO stores (name) VALUES ('Lowell')");
        sql("INSERT INTO stores (name) VALUES ('Boston')");
        sql("INSERT INTO employees (store_id, name) SELECT store_id, 'Ana' FROM stores WHERE name = 'Lowell'");
        sql("INSERT INTO employees (store_id, name) SELECT store_id, 'Ben' FROM stores WHERE name = 'Lowell'");
        sql("INSERT INTO employees (store_id, name) SELECT store_id, 'Chloe' FROM stores WHERE name = 'Boston'");
    }

    @Test
    void closingAddsUpSalesReturnsExpensesAndCommission() throws Exception {
        sell("Ana", "12000.00", MID_JANUARY);
        sell("Ana", "-500.00", MID_JANUARY.plusDays(1));
        sell("Ben", "800.50", MID_JANUARY);
        monthEnd.sell("Boston", "Chloe", new BigDecimal("999.00"), MID_JANUARY);
        spend("Lowell", "2026-01-31", "2500.25");
        spend("Lowell", "2026-02-01", "70.00");
        monthEnd.close("Lowell", JANUARY);

        MonthReport report = monthEnd.report("Lowell", JANUARY);
        assertEquals(3, report.salesCount());
        assertMoney("12300.50", report.revenue());
        assertMoney("2500.25", report.expenses());
        assertMoney("261.01", report.commission()); // Ana: 200 + 45, Ben: 16.01
        assertMoney("9539.24", report.profit());
        assertNull(report.previousRevenue());
        assertEquals(List.of("Ana", "Ben"), report.staff().stream().map(MonthReport.StaffLine::name).toList());
        assertMoney("11500.00", report.staff().get(0).sales());
        assertMoney("245.00", report.staff().get(0).commission());
    }

    @Test
    void aMonthRunsFromItsFirstSecondToItsLast() throws Exception {
        sell("Ana", "1.00", LocalDateTime.of(2025, 12, 31, 23, 59, 59));
        sell("Ana", "10.00", LocalDateTime.of(2026, 1, 1, 0, 0, 0));
        sell("Ana", "100.00", LocalDateTime.of(2026, 1, 31, 23, 59, 59));
        sell("Ana", "1000.00", LocalDateTime.of(2026, 2, 1, 0, 0, 0));
        assertMoney("110.00", monthEnd.netSales("Lowell", JANUARY));
        monthEnd.close("Lowell", JANUARY);
        assertMoney("110.00", monthEnd.report("Lowell", JANUARY).revenue());
    }

    @ParameterizedTest
    @CsvSource({"-50, 0", "0, 0", "0.25, 0.01", "9999.99, 200.00", "10000, 200.00", "10000.50, 200.02", "15000, 350.00"})
    void commissionIsHigherAboveTenThousand(BigDecimal sales, String expected) throws Exception {
        assertMoney(expected, number("SELECT month_end.commission_on(" + sales + ") FROM dual"));
    }

    @Test
    void aMonthWithNoSalesClosesAtZero() throws Exception {
        monthEnd.close("Lowell", JANUARY);
        MonthReport report = monthEnd.report("Lowell", JANUARY);
        assertEquals(0, report.salesCount());
        assertMoney("0", report.profit());
        assertTrue(report.staff().isEmpty());
    }

    @Test
    void theNextMonthShowsTheRevenueBefore() throws Exception {
        sell("Ana", "200.00", MID_JANUARY);
        sell("Ana", "250.00", MID_JANUARY.plusMonths(1));
        monthEnd.close("Lowell", JANUARY);
        monthEnd.close("Lowell", FEBRUARY);
        MonthReport report = monthEnd.report("Lowell", FEBRUARY);
        assertMoney("200.00", report.previousRevenue());
        assertTrue(App.format(report).contains("(+25.0% on the month before)"));
    }

    @Test
    void nothingInAClosedMonthCanChange() throws Exception {
        sell("Ana", "200.00", MID_JANUARY);
        sell("Ana", "300.00", MID_JANUARY.plusMonths(1));
        spend("Lowell", "2026-01-10", "50.00");
        monthEnd.close("Lowell", JANUARY);

        assertRefused("2026-01 is already closed for this store", () -> sell("Ana", "10.00", MID_JANUARY));
        assertBlocked("UPDATE sales SET amount = 1 WHERE amount = 200");
        assertBlocked("UPDATE sales SET sold_at = DATE '2026-02-05' WHERE amount = 200"); // moving a sale out
        assertBlocked("UPDATE sales SET sold_at = DATE '2026-01-05' WHERE amount = 300"); // moving a sale in
        assertBlocked("DELETE FROM sales WHERE amount = 200");
        assertBlocked("UPDATE expenses SET amount = 1");
        assertBlocked("DELETE FROM expenses");

        // Another month and another store are still open.
        sell("Ana", "10.00", MID_JANUARY.plusMonths(1));
        monthEnd.sell("Boston", "Chloe", BigDecimal.TEN, MID_JANUARY);
        assertMoney("200.00", monthEnd.netSales("Lowell", JANUARY));
    }

    @Test
    void reopeningAllowsAFixAndANewClose() throws Exception {
        sell("Ana", "200.00", MID_JANUARY);
        monthEnd.close("Lowell", JANUARY);
        monthEnd.reopen("Lowell", JANUARY);
        sell("Ben", "50.00", MID_JANUARY);
        monthEnd.close("Lowell", JANUARY);
        assertMoney("250.00", monthEnd.report("Lowell", JANUARY).revenue());
        assertEquals(2, monthEnd.report("Lowell", JANUARY).staff().size());
    }

    @Test
    void brokenRulesSayWhatIsWrong() throws Exception {
        YearMonth thisMonth = YearMonth.now();
        assertRefused("Unknown store: Paris", () -> monthEnd.close("Paris", JANUARY));
        assertRefused("No Chloe at Lowell", () -> sell("Chloe", "10.00", MID_JANUARY));
        assertRefused("Amounts have at most 2 decimals", () -> sell("Ana", "10.005", MID_JANUARY));
        assertRefused(thisMonth.plusMonths(1) + " has not ended yet",
                () -> monthEnd.close("Lowell", thisMonth.plusMonths(1)));
        assertRefused("2026-01 is not closed for Lowell", () -> monthEnd.report("Lowell", JANUARY));
        assertRefused("2026-01 is not closed for Lowell", () -> monthEnd.reopen("Lowell", JANUARY));
        monthEnd.close("Lowell", JANUARY);
        assertRefused("2026-01 is already closed for this store", () -> monthEnd.close("Lowell", JANUARY));
    }

    @Test
    void closeAllSkipsAStoreThatIsNotReadyAndClosesTheRest() throws Exception {
        long saleId = sellWithoutEmployee("Boston", "75.00");
        sell("Ana", "200.00", MID_JANUARY);

        CloseAllResult first = monthEnd.closeAll(JANUARY);
        assertEquals(1, first.closed());
        assertEquals(List.of(new CloseAllResult.Failure(
                "Boston", "Sales with no employee: 1, first is sale " + saleId)), first.failures());
        assertMoney("200.00", monthEnd.report("Lowell", JANUARY).revenue());
        assertRefused("2026-01 is not closed for Boston", () -> monthEnd.report("Boston", JANUARY));

        assertRefused("Sale " + saleId + " is not waiting for Ana", () -> monthEnd.assign(saleId, "Ana"));
        monthEnd.assign(saleId, "Chloe");
        assertEquals(new CloseAllResult(1, List.of()), monthEnd.closeAll(JANUARY));
        assertEquals("Chloe", monthEnd.report("Boston", JANUARY).staff().get(0).name());
        assertEquals(new CloseAllResult(0, List.of()), monthEnd.closeAll(JANUARY));
    }

    @Test
    void theCallerDecidesWhetherToKeepAClose() throws Exception {
        try (Connection connection = dataSource.getConnection()) {
            connection.setAutoCommit(false);
            callClose(connection);
            connection.rollback();
        }
        assertRefused("2026-01 is not closed for Lowell", () -> monthEnd.report("Lowell", JANUARY));
    }

    @Test
    void closingWaitsForASaleThatIsStillBeingSaved() throws Exception {
        ExecutorService pool = Executors.newSingleThreadExecutor();
        try (Connection till = dataSource.getConnection(); Statement statement = till.createStatement()) {
            till.setAutoCommit(false);
            statement.executeUpdate("""
                    INSERT INTO sales (store_id, employee_id, sold_at, amount)
                    SELECT store_id, employee_id, DATE '2026-01-20', 60 FROM employees WHERE name = 'Ana'""");
            Future<?> close = pool.submit(() -> {
                monthEnd.close("Lowell", JANUARY);
                return null;
            });
            assertThrows(TimeoutException.class, () -> close.get(2, TimeUnit.SECONDS));
            till.commit();
            close.get(30, TimeUnit.SECONDS);
        } finally {
            pool.shutdownNow();
        }
        assertMoney("60.00", monthEnd.report("Lowell", JANUARY).revenue());
    }

    @Test
    void aSaleThatArrivesDuringACloseIsRefusedOnceItIsDone() throws Exception {
        ExecutorService pool = Executors.newSingleThreadExecutor();
        try (Connection closing = dataSource.getConnection()) {
            closing.setAutoCommit(false);
            callClose(closing);
            Future<?> sale = pool.submit(() -> {
                assertRefused("2026-01 is already closed for this store", () -> sell("Ana", "60.00", MID_JANUARY));
            });
            assertThrows(TimeoutException.class, () -> sale.get(2, TimeUnit.SECONDS));
            closing.commit();
            sale.get(30, TimeUnit.SECONDS);
        } finally {
            pool.shutdownNow();
        }
        assertMoney("0", monthEnd.netSales("Lowell", JANUARY));
    }

    @Test
    void onlyOneOfManyClosesAtTheSameTimeWins() throws Exception {
        sell("Ana", "200.00", MID_JANUARY);
        ExecutorService pool = Executors.newFixedThreadPool(8);
        int closed = 0;
        try {
            List<Callable<Boolean>> attempts = new ArrayList<>();
            for (int i = 0; i < 8; i++) {
                attempts.add(() -> {
                    try {
                        monthEnd.close("Lowell", JANUARY);
                        return true;
                    } catch (ReportException e) {
                        assertEquals("2026-01 is already closed for this store", e.getMessage());
                        return false;
                    }
                });
            }
            for (Future<Boolean> attempt : pool.invokeAll(attempts)) if (attempt.get()) closed++;
        } finally {
            pool.shutdownNow();
        }
        assertEquals(1, closed);
        assertMoney("200.00", monthEnd.report("Lowell", JANUARY).revenue());
    }

    @Test
    void installingAgainKeepsTheData() throws Exception {
        sell("Ana", "200.00", MID_JANUARY);
        monthEnd.close("Lowell", JANUARY);
        monthEnd.install();
        assertMoney("200.00", monthEnd.report("Lowell", JANUARY).revenue());
    }

    @Test
    void plsqlThatDoesNotCompileIsReported() throws Exception {
        try (Connection connection = dataSource.getConnection()) {
            IllegalStateException error = assertThrows(IllegalStateException.class, () -> SqlScript.run(connection,
                    "CREATE OR REPLACE PROCEDURE broken AS\nBEGIN\n  no_such_thing;\nEND;\n/\n"));
            assertTrue(error.getMessage().contains("PROCEDURE BROKEN line 3"), error.getMessage());
        } finally {
            sql("DROP PROCEDURE broken");
        }
    }

    private static void sell(String employee, String amount, LocalDateTime soldAt) throws Exception {
        monthEnd.sell("Lowell", employee, new BigDecimal(amount), soldAt);
    }

    private static long sellWithoutEmployee(String store, String amount) throws SQLException {
        sql("INSERT INTO sales (store_id, sold_at, amount) SELECT store_id, DATE '2026-01-15', " + amount
                + " FROM stores WHERE name = '" + store + "'");
        return number("SELECT MAX(sale_id) FROM sales WHERE employee_id IS NULL").longValueExact();
    }

    private static void spend(String store, String day, String amount) throws SQLException {
        sql("INSERT INTO expenses (store_id, spent_on, category, amount) SELECT store_id, DATE '" + day
                + "', 'Rent', " + amount + " FROM stores WHERE name = '" + store + "'");
    }

    private static void callClose(Connection connection) throws SQLException {
        try (CallableStatement call = connection.prepareCall("{call month_end.close_month('Lowell', DATE '2026-01-01')}")) {
            call.execute();
        }
    }

    private static void sql(String sql) throws SQLException { TestDatabase.execute(dataSource, sql); }

    private static BigDecimal number(String query) throws SQLException {
        try (Connection connection = dataSource.getConnection();
             Statement statement = connection.createStatement();
             ResultSet row = statement.executeQuery(query)) {
            row.next();
            return row.getBigDecimal(1);
        }
    }

    /** Oracle drops trailing zeros, so 50.00 comes back as 50. Compare the value, not the text. */
    private static void assertMoney(String expected, BigDecimal actual) {
        assertEquals(0, new BigDecimal(expected).compareTo(actual), "Expected " + expected + " but was " + actual);
    }

    private static void assertRefused(String message, Executable action) {
        assertEquals(message, assertThrows(ReportException.class, action).getMessage());
    }

    /** Plain SQL, with no help from the Java code: the triggers have to stop it. */
    private static void assertBlocked(String sql) {
        assertEquals(20003, assertThrows(SQLException.class, () -> sql(sql)).getErrorCode(), sql);
    }
}
