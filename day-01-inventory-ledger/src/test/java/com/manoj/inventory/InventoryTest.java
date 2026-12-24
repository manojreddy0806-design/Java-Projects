package com.manoj.inventory;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.ObjectOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class InventoryTest {
    private Inventory inventory;

    @BeforeEach
    void setUp() {
        inventory = new Inventory();
        inventory.add(new Product("IP15", "iPhone 15", 79_999, 3));
        inventory.add(new Product("CASE", "Phone case", 1_999, 10));
    }

    @Test
    void receivingAndSellingChangesStock() {
        inventory.receive("IP15", 10);
        inventory.sell("IP15", 4);
        assertEquals(6, inventory.stockOf("IP15"));
        assertEquals(2, inventory.ledger().size());
    }

    @Test
    void overSellingIsRejectedAndLeavesNoTrace() {
        inventory.receive("IP15", 2);
        assertThrows(InventoryException.class, () -> inventory.sell("IP15", 3));
        assertEquals(2, inventory.stockOf("IP15"));
        assertEquals(1, inventory.ledger().size());
    }

    @Test
    void badInputIsRejected() {
        assertThrows(InventoryException.class, () -> inventory.sell("NOPE", 1));
        assertThrows(IllegalArgumentException.class, () -> inventory.receive("IP15", 0));
        assertThrows(IllegalArgumentException.class, () -> inventory.receive("IP15", -5));
        assertThrows(InventoryException.class, () -> inventory.add(new Product("IP15", "Again", 1, 1)));
    }

    @Test
    void lowStockIncludesTheReorderLevelItself() {
        inventory.receive("IP15", 3);
        inventory.receive("CASE", 11);
        assertEquals(List.of("IP15"), inventory.lowStock().stream().map(Product::sku).toList());
    }

    @Test
    void bestSellersAreOrderedAndLimited() {
        inventory.receive("IP15", 10);
        inventory.receive("CASE", 10);
        inventory.sell("IP15", 2);
        inventory.sell("CASE", 3);
        inventory.sell("CASE", 3);
        assertEquals(List.of("CASE", "IP15"), new ArrayList<>(inventory.bestSellers(5).keySet()));
        assertEquals(6, inventory.bestSellers(1).get("CASE"));
    }

    @Test
    void stockValueIsExact() {
        inventory.receive("IP15", 2);
        inventory.receive("CASE", 1);
        assertEquals(161_997, inventory.stockValueCents());
    }

    @Test
    void manyTillsCannotSellMoreThanExists() throws Exception {
        inventory.receive("IP15", 100);
        ExecutorService tills = Executors.newFixedThreadPool(8);
        CountDownLatch open = new CountDownLatch(1);
        List<Future<Boolean>> sales = new ArrayList<>();
        for (int i = 0; i < 500; i++) {
            sales.add(tills.submit(() -> {
                open.await();
                try {
                    inventory.sell("IP15", 1);
                    return true;
                } catch (InventoryException soldOut) {
                    return false;
                }
            }));
        }
        open.countDown();
        int sold = 0;
        for (Future<Boolean> sale : sales) if (sale.get()) sold++;
        tills.shutdown();
        assertEquals(100, sold);
        assertEquals(0, inventory.stockOf("IP15"));
    }

    @Test
    void savedInventoryLoadsBack(@TempDir Path dir) throws IOException {
        InventoryStore store = new InventoryStore(dir.resolve("inventory.ser"));
        inventory.receive("IP15", 7);
        store.save(inventory);
        Inventory loaded = store.load();
        assertEquals(7, loaded.stockOf("IP15"));
        assertEquals(inventory.ledger(), loaded.ledger());
    }

    @Test
    void unexpectedClassesInTheFileAreRefused(@TempDir Path dir) throws IOException {
        Path file = dir.resolve("inventory.ser");
        try (ObjectOutputStream out = new ObjectOutputStream(Files.newOutputStream(file))) {
            out.writeObject(new java.net.URL("http://example.com"));
        }
        assertThrows(IOException.class, () -> new InventoryStore(file).load());
    }

    @Test
    void commandsWorkEndToEnd() {
        App.run(inventory, "add PX8 699.50 2 Pixel 8 Pro");
        assertEquals("PX8 now has 5", App.run(inventory, "receive PX8 5"));
        assertTrue(App.run(inventory, "report").contains("$3497.50"));
        assertThrows(IllegalArgumentException.class, () -> App.run(inventory, "sell PX8"));
    }

        @Test
    void returnedItemsGoBackIntoStock() {
        inventory.receive("IP15", 5);
        inventory.sell("IP15", 2);
        inventory.returnItem("IP15", 1);
        assertEquals(4, inventory.stockOf("IP15"));
    }
}
