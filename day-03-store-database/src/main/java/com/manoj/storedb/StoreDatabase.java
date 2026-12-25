package com.manoj.storedb;

import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import javax.sql.DataSource;

/** Stock and sales for many stores, kept in MySQL. Every method opens and closes its own connection. */
public class StoreDatabase {
    private final DataSource dataSource;

    public StoreDatabase(DataSource dataSource) { this.dataSource = dataSource; }

    /** Safe to run again: tables that already exist are left alone. */
    public void createTables() throws SQLException, IOException {
        String schema;
        try (InputStream in = StoreDatabase.class.getResourceAsStream("/schema.sql")) {
            schema = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
        try (Connection connection = dataSource.getConnection(); Statement statement = connection.createStatement()) {
            for (String sql : schema.split(";")) {
                if (!sql.isBlank()) statement.execute(sql);
            }
        }
    }

    public void addStore(String name) throws SQLException {
        try (Connection connection = dataSource.getConnection();
             PreparedStatement insert = connection.prepareStatement("INSERT INTO stores (name) VALUES (?)")) {
            insert.setString(1, name);
            insert.executeUpdate();
        }
    }

    public void addProduct(String sku, String name, BigDecimal price) throws SQLException {
        try (Connection connection = dataSource.getConnection();
             PreparedStatement insert = connection.prepareStatement(
                     "INSERT INTO products (sku, name, price) VALUES (?, ?, ?)")) {
            insert.setString(1, sku);
            insert.setString(2, name);
            insert.setBigDecimal(3, price);
            insert.executeUpdate();
        }
    }

    public void receive(String store, String sku, int quantity) throws SQLException {
        if (quantity <= 0) throw new StoreException("Quantity must be more than 0");
        try (Connection connection = dataSource.getConnection();
             PreparedStatement upsert = connection.prepareStatement("""
                     INSERT INTO stock (store_id, product_id, quantity) VALUES (?, ?, ?) AS arrived
                     ON DUPLICATE KEY UPDATE quantity = stock.quantity + arrived.quantity""")) {
            upsert.setInt(1, storeId(connection, store));
            upsert.setInt(2, findProduct(connection, sku).id());
            upsert.setInt(3, quantity);
            upsert.executeUpdate();
        }
    }

    /**
     * Records one sale and takes its items out of stock, as one transaction: either all of it is saved
     * or none of it is. Returns the new sale's id.
     */
    public long sell(String store, Map<String, Integer> items, LocalDateTime soldAt) throws SQLException {
        if (items.isEmpty()) throw new StoreException("A sale needs at least one item");
        try (Connection connection = dataSource.getConnection()) {
            connection.setAutoCommit(false);
            try {
                long saleId = sell(connection, storeId(connection, store), items, soldAt);
                connection.commit();
                return saleId;
            } catch (SQLException | RuntimeException e) {
                connection.rollback();
                throw e;
            }
        }
    }

    private static long sell(Connection connection, int storeId, Map<String, Integer> items, LocalDateTime soldAt)
            throws SQLException {
        long saleId = insertSale(connection, storeId, soldAt);
        try (PreparedStatement takeStock = connection.prepareStatement("""
                     UPDATE stock SET quantity = quantity - ?
                     WHERE store_id = ? AND product_id = ? AND quantity >= ?""");
             PreparedStatement insertItem = connection.prepareStatement(
                     "INSERT INTO sale_items (sale_id, product_id, quantity, unit_price) VALUES (?, ?, ?, ?)")) {
            // Sorted, so two sales of the same products lock the stock rows in the same order.
            // Without this, each could wait for a row the other holds: a deadlock.
            for (Map.Entry<String, Integer> item : new TreeMap<>(items).entrySet()) {
                int quantity = item.getValue();
                if (quantity <= 0) throw new StoreException("Quantity must be more than 0");
                Product product = findProduct(connection, item.getKey());

                takeStock.setInt(1, quantity);
                takeStock.setInt(2, storeId);
                takeStock.setInt(3, product.id());
                takeStock.setInt(4, quantity);
                if (takeStock.executeUpdate() == 0) throw new StoreException("Not enough " + item.getKey() + " in stock");

                insertItem.setLong(1, saleId);
                insertItem.setInt(2, product.id());
                insertItem.setInt(3, quantity);
                insertItem.setBigDecimal(4, product.price());
                insertItem.addBatch();
            }
            insertItem.executeBatch();
        }
        return saleId;
    }

    private static long insertSale(Connection connection, int storeId, LocalDateTime soldAt) throws SQLException {
        try (PreparedStatement insert = connection.prepareStatement(
                "INSERT INTO sales (store_id, sold_at) VALUES (?, ?)", Statement.RETURN_GENERATED_KEYS)) {
            insert.setInt(1, storeId);
            insert.setObject(2, soldAt);
            insert.executeUpdate();
            try (ResultSet keys = insert.getGeneratedKeys()) {
                keys.next();
                return keys.getLong(1);
            }
        }
    }

    /** How many of a product a store has, or 0 if it never received any. */
    public int stock(String store, String sku) throws SQLException {
        try (Connection connection = dataSource.getConnection();
             PreparedStatement select = connection.prepareStatement(
                     "SELECT quantity FROM stock WHERE store_id = ? AND product_id = ?")) {
            select.setInt(1, storeId(connection, store));
            select.setInt(2, findProduct(connection, sku).id());
            try (ResultSet row = select.executeQuery()) {
                return row.next() ? row.getInt("quantity") : 0;
            }
        }
    }

    /** What one store sold in one month, best earner first. */
    public List<ProductSales> monthlyReport(String store, YearMonth month) throws SQLException {
        List<ProductSales> report = new ArrayList<>();
        try (Connection connection = dataSource.getConnection();
             PreparedStatement select = connection.prepareStatement("""
                     SELECT p.sku, SUM(i.quantity) AS units, SUM(i.quantity * i.unit_price) AS revenue
                     FROM sales s
                     JOIN sale_items i ON i.sale_id = s.sale_id
                     JOIN products p ON p.product_id = i.product_id
                     WHERE s.store_id = ? AND s.sold_at >= ? AND s.sold_at < ?
                     GROUP BY p.product_id, p.sku
                     ORDER BY revenue DESC, p.sku""")) {
            select.setInt(1, storeId(connection, store));
            select.setObject(2, month.atDay(1).atStartOfDay());
            select.setObject(3, month.plusMonths(1).atDay(1).atStartOfDay());
            try (ResultSet row = select.executeQuery()) {
                while (row.next()) {
                    report.add(new ProductSales(row.getString("sku"), row.getInt("units"), row.getBigDecimal("revenue")));
                }
            }
        }
        return report;
    }

    static int storeId(Connection connection, String name) throws SQLException {
        try (PreparedStatement select = connection.prepareStatement("SELECT store_id FROM stores WHERE name = ?")) {
            select.setString(1, name);
            try (ResultSet row = select.executeQuery()) {
                if (!row.next()) throw new StoreException("Unknown store: " + name);
                return row.getInt("store_id");
            }
        }
    }

    private record Product(int id, BigDecimal price) {}

    private static Product findProduct(Connection connection, String sku) throws SQLException {
        try (PreparedStatement select = connection.prepareStatement(
                "SELECT product_id, price FROM products WHERE sku = ?")) {
            select.setString(1, sku);
            try (ResultSet row = select.executeQuery()) {
                if (!row.next()) throw new StoreException("Unknown product: " + sku);
                return new Product(row.getInt("product_id"), row.getBigDecimal("price"));
            }
        }
    }
}
