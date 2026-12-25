package com.manoj.storedb;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Random;
import javax.sql.DataSource;

/** Fills an empty database with made-up stores, products and one year of sales. */
public class DemoData {
    static final List<String> STORES = List.of("Boston", "Cambridge", "Lowell", "Quincy", "Worcester");
    private static final int BATCH_SIZE = 1_000;
    private static final int MINUTES_IN_2026 = 365 * 24 * 60;

    private record Item(String sku, String name, String price) {}

    private static final List<Item> PRODUCTS = List.of(
            new Item("IP15", "iPhone 15", "799.99"),
            new Item("PX8", "Pixel 8", "699.50"),
            new Item("CASE", "Phone case", "19.99"),
            new Item("CHARGER", "USB-C charger", "24.99"));

    private final DataSource dataSource;

    public DemoData(DataSource dataSource) { this.dataSource = dataSource; }

    /** The same count always makes the same data, because the random numbers start from a fixed seed. */
    public void load(int saleCount) throws SQLException {
        try (Connection connection = dataSource.getConnection()) {
            try (Statement statement = connection.createStatement();
                 ResultSet row = statement.executeQuery("SELECT EXISTS (SELECT 1 FROM stores)")) {
                row.next();
                if (row.getBoolean(1)) throw new StoreException("The database already has data");
            }
        }
        StoreDatabase database = new StoreDatabase(dataSource);
        for (Item product : PRODUCTS) database.addProduct(product.sku(), product.name(), new BigDecimal(product.price()));
        for (String store : STORES) {
            database.addStore(store);
            for (Item product : PRODUCTS) database.receive(store, product.sku(), 20);
        }
        loadSales(saleCount);
    }

    /** Past sales go in as batches and leave stock alone, which is much faster than one sell() call each. */
    private void loadSales(int saleCount) throws SQLException {
        Random random = new Random(42);
        LocalDateTime newYear = LocalDateTime.of(2026, 1, 1, 0, 0);
        try (Connection connection = dataSource.getConnection();
             PreparedStatement sale = connection.prepareStatement(
                     "INSERT INTO sales (sale_id, store_id, sold_at) VALUES (?, ?, ?)");
             PreparedStatement item = connection.prepareStatement("""
                     INSERT INTO sale_items (sale_id, product_id, quantity, unit_price)
                     SELECT ?, product_id, ?, price FROM products WHERE sku = ?""")) {
            int[] storeIds = new int[STORES.size()];
            for (int i = 0; i < storeIds.length; i++) storeIds[i] = StoreDatabase.storeId(connection, STORES.get(i));

            connection.setAutoCommit(false);
            for (int id = 1; id <= saleCount; id++) {
                sale.setLong(1, id);
                sale.setInt(2, storeIds[random.nextInt(storeIds.length)]);
                sale.setObject(3, newYear.plusMinutes(random.nextInt(MINUTES_IN_2026)));
                sale.addBatch();

                item.setLong(1, id);
                item.setInt(2, 1 + random.nextInt(3));
                item.setString(3, PRODUCTS.get(random.nextInt(PRODUCTS.size())).sku());
                item.addBatch();

                if (id % BATCH_SIZE == 0 || id == saleCount) {
                    sale.executeBatch(); // first, because items point at their sale
                    item.executeBatch();
                    connection.commit();
                }
            }
            try (Statement statement = connection.createStatement()) {
                statement.execute("ANALYZE TABLE sales, sale_items"); // refreshes what the optimizer knows
            }
        }
    }
}
