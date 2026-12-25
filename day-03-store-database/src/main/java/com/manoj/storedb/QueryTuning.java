package com.manoj.storedb;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import javax.sql.DataSource;

/**
 * Runs one question, "how many sales did this store make this month?", three ways and counts the rows
 * MySQL reads for each. Rows read are used instead of time because time changes with the computer.
 */
public class QueryTuning {
    /** plan is the access type from EXPLAIN: ALL reads the whole table, ref one key, range part of an index. */
    public record Result(String name, String plan, String index, long rowsRead, int sales) {}

    private static final String BY_FUNCTION = "WHERE store_id = ? AND YEAR(sold_at) = ? AND MONTH(sold_at) = ?";
    private static final String BY_RANGE = "WHERE store_id = ? AND sold_at >= ? AND sold_at < ?";

    private final DataSource dataSource;

    public QueryTuning(DataSource dataSource) { this.dataSource = dataSource; }

    public List<Result> compare(String store, YearMonth month) throws SQLException {
        List<Result> results = new ArrayList<>();
        try (Connection connection = dataSource.getConnection()) {
            int storeId = StoreDatabase.storeId(connection, store);
            Object[] parts = {storeId, month.getYear(), month.getMonthValue()};
            Object[] range = {storeId, month.atDay(1).atStartOfDay(), month.plusMonths(1).atDay(1).atStartOfDay()};

            results.add(measure(connection, "No index",
                    "SELECT COUNT(*) FROM sales IGNORE INDEX (idx_sales_store_time) " + BY_RANGE, range));
            // The function hides sold_at from the index, so only the store half of the index helps.
            results.add(measure(connection, "Index, but date inside a function",
                    "SELECT COUNT(*) FROM sales " + BY_FUNCTION, parts));
            results.add(measure(connection, "Index and date range",
                    "SELECT COUNT(*) FROM sales " + BY_RANGE, range));
        }
        return results;
    }

    private static Result measure(Connection connection, String name, String sql, Object[] values) throws SQLException {
        String plan;
        String index;
        try (PreparedStatement explain = prepare(connection, "EXPLAIN " + sql, values);
             ResultSet row = explain.executeQuery()) {
            row.next();
            plan = row.getString("type");
            index = row.getString("key");
        }
        try (PreparedStatement select = prepare(connection, sql, values)) {
            long before = rowsReadSoFar(connection);
            int sales;
            try (ResultSet row = select.executeQuery()) {
                row.next();
                sales = row.getInt(1);
            }
            return new Result(name, plan, index, rowsReadSoFar(connection) - before, sales);
        }
    }

    private static PreparedStatement prepare(Connection connection, String sql, Object[] values) throws SQLException {
        PreparedStatement statement = connection.prepareStatement(sql);
        for (int i = 0; i < values.length; i++) statement.setObject(i + 1, values[i]);
        return statement;
    }

    /** MySQL counts every row this connection reads: _next is along an index, _rnd_next is a table scan. */
    private static long rowsReadSoFar(Connection connection) throws SQLException {
        long total = 0;
        try (Statement statement = connection.createStatement();
             ResultSet row = statement.executeQuery("""
                     SHOW SESSION STATUS
                     WHERE Variable_name IN ('Handler_read_next', 'Handler_read_rnd_next')""")) {
            while (row.next()) total += row.getLong("Value");
        }
        return total;
    }
}
