package com.manoj.orders;

import org.springframework.jdbc.core.JdbcTemplate;

/** Puts the test database in a known state, and looks at it without going through Hibernate. */
public class TestStore {
    private final JdbcTemplate sql;

    public TestStore(JdbcTemplate sql) {
        this.sql = sql;
    }

    public void reset() {
        sql.execute("TRUNCATE order_lines, orders, products RESTART IDENTITY");
        add("IP15", "iPhone 15", "699.00", 10);
        add("CASE", "Clear case", "19.99", 100);
        add("CHARGER", "USB-C charger", "24.50", 2);
    }

    private void add(String sku, String name, String price, int stock) {
        sql.update("INSERT INTO products VALUES (?, ?, ?::numeric, ?)", sku, name, price, stock);
    }

    public int stock(String sku) {
        return sql.queryForObject("SELECT stock FROM products WHERE sku = ?", Integer.class, sku);
    }

    public int count(String table) {
        return sql.queryForObject("SELECT count(*) FROM " + table, Integer.class);
    }
}
