package com.manoj.catalog.products;

import static org.junit.jupiter.api.Assertions.*;

import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ProductStoreTest {
    @TempDir
    Path dir;
    private ProductStore store;

    @BeforeEach
    void open() throws Exception {
        store = new ProductStore(dir.toString());
    }

    @Test
    void keepsProductsAfterARestart() throws Exception {
        store.add(phone("IP15", "699.00", 0));
        store.add(phone("PIXEL-9", "599.00", 0));
        store.replace(phone("IP15", "649.00", 1));
        store.remove("PIXEL-9");

        ProductStore reopened = new ProductStore(dir.toString());
        assertEquals(List.of(phone("IP15", "649.00", 2)), List.copyOf(reopened.all()));
    }

    @Test
    void refusesASkuThatIsAlreadyThere() {
        store.add(phone("IP15", "699.00", 0));
        assertThrows(ConflictException.class, () -> store.add(phone("IP15", "1.00", 0)));
        assertEquals(new BigDecimal("699.00"), store.find("IP15").orElseThrow().price());
    }

    @Test
    void cannotChangeOrRemoveAProductThatIsNotThere() {
        assertThrows(NotFoundException.class, () -> store.replace(phone("IP15", "699.00", 1)));
        assertThrows(NotFoundException.class, () -> store.remove("IP15"));
    }

    @Test
    void onlyOneOfEightPeopleChangingTheSameVersionWins() throws Exception {
        store.add(phone("IP15", "699.00", 0));
        List<Callable<Boolean>> changes = new ArrayList<>();
        for (int i = 1; i <= 8; i++) {
            Product change = phone("IP15", i + "00.00", 1);
            changes.add(() -> {
                try {
                    store.replace(change);
                    return true;
                } catch (ConflictException e) {
                    return false;
                }
            });
        }

        ExecutorService people = Executors.newFixedThreadPool(8);
        int saved = 0;
        try {
            for (Future<Boolean> result : people.invokeAll(changes)) if (result.get()) saved++;
        } finally {
            people.shutdown();
        }
        assertEquals(1, saved);
        assertEquals(2, store.find("IP15").orElseThrow().version());
    }

    @Test
    void aChangeThatCannotBeSavedIsNotShown() throws Exception {
        store.add(phone("IP15", "699.00", 0));
        // A folder where the new file should go makes the save fail.
        Files.createDirectory(dir.resolve("catalog.json.new"));

        assertThrows(UncheckedIOException.class, () -> store.replace(phone("IP15", "1.00", 1)));
        assertEquals(phone("IP15", "699.00", 1), store.find("IP15").orElseThrow());
        assertEquals(1, new ProductStore(dir.toString()).all().size());
    }

    private static Product phone(String sku, String price, int version) {
        return new Product(sku, "Phone " + sku, Category.PHONES, new BigDecimal(price), false, version);
    }
}
