package com.manoj.storedb;

import java.sql.Connection;
import java.sql.Statement;
import java.util.List;
import javax.sql.DataSource;

/** Gives each test fresh, empty tables in the store_test database. */
class TestDatabase {
    static DataSource empty() throws Exception {
        String url = System.getenv().getOrDefault("TEST_DB_URL", "jdbc:mysql://localhost:3307/store_test");
        String password = System.getenv().getOrDefault("DB_PASSWORD", "local-only");
        DataSource dataSource = App.connect(url, "store", password);
        try (Connection connection = dataSource.getConnection(); Statement statement = connection.createStatement()) {
            // Children first, because a table cannot be dropped while another one points at it.
            for (String table : List.of("sale_items", "sales", "stock", "products", "stores")) {
                statement.execute("DROP TABLE IF EXISTS " + table);
            }
        }
        new StoreDatabase(dataSource).createTables();
        return dataSource;
    }
}
