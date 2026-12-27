package com.manoj.monthend;

import java.io.IOException;
import java.math.BigDecimal;
import java.sql.CallableStatement;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import javax.sql.DataSource;

/** Calls the month_end package. The rules live in PL/SQL; this class handles calls, results and transactions. */
public class MonthEnd {
    private final DataSource dataSource;

    public MonthEnd(DataSource dataSource) { this.dataSource = dataSource; }

    /** Safe to run again: existing tables are kept and the package is replaced. */
    public void install() throws SQLException, IOException {
        try (Connection connection = dataSource.getConnection()) {
            SqlScript.runResource(connection, "/tables.sql");
            SqlScript.runResource(connection, "/month_end.sql");
        }
    }

    public void loadDemo() throws SQLException, IOException {
        inTransaction(connection -> {
            SqlScript.runResource(connection, "/demo.sql");
            return null;
        });
    }

    /** Records a sale, or a return when the amount is negative. */
    public void sell(String store, String employee, BigDecimal amount, LocalDateTime soldAt)
            throws SQLException, IOException {
        // Oracle would round a third decimal place without saying so.
        if (amount.stripTrailingZeros().scale() > 2) throw new ReportException("Amounts have at most 2 decimals");
        inTransaction(connection -> {
            try (PreparedStatement insert = connection.prepareStatement("""
                    INSERT INTO sales (store_id, employee_id, sold_at, amount)
                    SELECT s.store_id, e.employee_id, ?, ?
                    FROM stores s JOIN employees e ON e.store_id = s.store_id
                    WHERE s.name = ? AND e.name = ?""")) {
                insert.setObject(1, soldAt);
                insert.setBigDecimal(2, amount);
                insert.setString(3, store);
                insert.setString(4, employee);
                if (insert.executeUpdate() == 0) throw new ReportException("No " + employee + " at " + store);
                return null;
            }
        });
    }

    /** Says who made a sale that was saved without an employee. */
    public void assign(long saleId, String employee) throws SQLException, IOException {
        inTransaction(connection -> {
            try (PreparedStatement update = connection.prepareStatement("""
                    UPDATE sales s
                    SET employee_id = (SELECT e.employee_id FROM employees e
                                       WHERE e.store_id = s.store_id AND e.name = ?)
                    WHERE s.sale_id = ? AND s.employee_id IS NULL
                      AND EXISTS (SELECT 1 FROM employees e WHERE e.store_id = s.store_id AND e.name = ?)""")) {
                update.setString(1, employee);
                update.setLong(2, saleId);
                update.setString(3, employee);
                if (update.executeUpdate() == 0) {
                    throw new ReportException("Sale " + saleId + " is not waiting for " + employee);
                }
                return null;
            }
        });
    }

    public BigDecimal netSales(String store, YearMonth month) throws SQLException, IOException {
        return inTransaction(connection -> {
            try (CallableStatement call = connection.prepareCall("{? = call month_end.net_sales(?, ?)}")) {
                call.registerOutParameter(1, Types.NUMERIC);
                call.setString(2, store);
                call.setObject(3, month.atDay(1));
                call.execute();
                return call.getBigDecimal(1);
            }
        });
    }

    public void close(String store, YearMonth month) throws SQLException, IOException {
        callForStore("{call month_end.close_month(?, ?)}", store, month);
    }

    public void reopen(String store, YearMonth month) throws SQLException, IOException {
        callForStore("{call month_end.reopen_month(?, ?)}", store, month);
    }

    private void callForStore(String sql, String store, YearMonth month) throws SQLException, IOException {
        inTransaction(connection -> {
            try (CallableStatement call = connection.prepareCall(sql)) {
                call.setString(1, store);
                call.setObject(2, month.atDay(1));
                call.execute();
                return null;
            }
        });
    }

    /** Closes every store it can. One store that is not ready does not hold back the others. */
    public CloseAllResult closeAll(YearMonth month) throws SQLException, IOException {
        return inTransaction(connection -> {
            try (CallableStatement call = connection.prepareCall("{call month_end.close_all(?, ?, ?)}")) {
                call.setObject(1, month.atDay(1));
                call.registerOutParameter(2, Types.INTEGER);
                call.registerOutParameter(3, Types.REF_CURSOR);
                call.execute();
                List<CloseAllResult.Failure> failures = new ArrayList<>();
                try (ResultSet row = call.getObject(3, ResultSet.class)) {
                    while (row.next()) {
                        failures.add(new CloseAllResult.Failure(row.getString("store"), row.getString("reason")));
                    }
                }
                return new CloseAllResult(call.getInt(2), failures);
            }
        });
    }

    public MonthReport report(String store, YearMonth month) throws SQLException, IOException {
        return inTransaction(connection -> {
            try (CallableStatement call = connection.prepareCall("{call month_end.open_report(?, ?, ?, ?)}")) {
                call.setString(1, store);
                call.setObject(2, month.atDay(1));
                call.registerOutParameter(3, Types.REF_CURSOR);
                call.registerOutParameter(4, Types.REF_CURSOR);
                call.execute();
                List<MonthReport.StaffLine> staff = new ArrayList<>();
                try (ResultSet summary = call.getObject(3, ResultSet.class);
                     ResultSet row = call.getObject(4, ResultSet.class)) {
                    while (row.next()) {
                        staff.add(new MonthReport.StaffLine(
                                row.getString("name"), row.getBigDecimal("sales"), row.getBigDecimal("commission")));
                    }
                    summary.next();
                    return new MonthReport(store, month, summary.getInt("sales_count"),
                            summary.getBigDecimal("revenue"), summary.getBigDecimal("expenses"),
                            summary.getBigDecimal("commission"), summary.getBigDecimal("profit"),
                            summary.getBigDecimal("previous_revenue"), staff);
                }
            }
        });
    }

    private interface Work<T> {
        T run(Connection connection) throws SQLException, IOException;
    }

    /** Keeps all of the work or none of it. The package never commits, so this is the only place that does. */
    private <T> T inTransaction(Work<T> work) throws SQLException, IOException {
        try (Connection connection = dataSource.getConnection()) {
            connection.setAutoCommit(false);
            try {
                T result = work.run(connection);
                connection.commit();
                return result;
            } catch (SQLException e) {
                connection.rollback();
                if (isRule(e)) throw new ReportException(ruleMessage(e));
                throw e;
            } catch (IOException | RuntimeException e) {
                connection.rollback();
                throw e;
            }
        }
    }

    /** Oracle keeps -20000 to -20999 for errors raised by our own PL/SQL. */
    private static boolean isRule(SQLException e) { return e.getErrorCode() >= 20000 && e.getErrorCode() <= 20999; }

    /** "ORA-20001: Unknown store: X", followed by lines saying where it was raised, becomes "Unknown store: X". */
    private static String ruleMessage(SQLException e) {
        return e.getMessage().lines().findFirst().orElse("").replaceFirst("^ORA-\\d+: ", "");
    }
}
