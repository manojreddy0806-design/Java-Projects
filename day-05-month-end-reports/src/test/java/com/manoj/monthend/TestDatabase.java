package com.manoj.monthend;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;
import javax.sql.DataSource;

/** The store_test schema, which holds nothing but test data. */
class TestDatabase {
    // Reports first, because the triggers refuse to delete sales from a closed month.
    private static final List<String> TABLES =
            List.of("month_end_staff", "month_end_reports", "sales", "expenses", "employees", "stores");

    /**
     * The tests share 10 connections. Opening a new one for every statement means hundreds in a few
     * seconds, and Oracle's listener then starts to refuse them with ORA-12516.
     */
    static HikariDataSource connect() throws SQLException {
        String url = System.getenv().getOrDefault("TEST_DB_URL", "jdbc:oracle:thin:@//localhost:1522/FREEPDB1");
        HikariConfig config = new HikariConfig();
        config.setDataSource(App.connect(url, "store_test", "local-only"));
        config.setMaximumPoolSize(10);
        return new HikariDataSource(config);
    }

    static void dropTables(DataSource dataSource) throws SQLException {
        for (String table : TABLES) execute(dataSource, "DROP TABLE IF EXISTS " + table + " CASCADE CONSTRAINTS PURGE");
    }

    static void deleteRows(DataSource dataSource) throws SQLException {
        for (String table : TABLES) execute(dataSource, "DELETE FROM " + table);
    }

    static int execute(DataSource dataSource, String sql) throws SQLException {
        try (Connection connection = dataSource.getConnection(); Statement statement = connection.createStatement()) {
            return statement.executeUpdate(sql);
        }
    }
}
