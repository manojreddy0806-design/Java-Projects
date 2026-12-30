package com.manoj.catalog.products;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Collection;
import java.util.Collections;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Repository;

/**
 * Keeps the products in memory and in one JSON file. The map is never edited. Each change makes a
 * new map, saves it, and only then shows it to readers, so readers need no lock.
 */
@Repository
public class ProductStore {
    private final ObjectMapper json = new ObjectMapper();
    private final Path file;
    private volatile Map<String, Product> products = Map.of();

    public ProductStore(@Value("${catalog.dir}") String dir) throws IOException {
        file = Files.createDirectories(Path.of(dir)).resolve("catalog.json");
        if (Files.exists(file)) {
            Map<String, Product> saved = new TreeMap<>();
            for (Product product : json.readValue(file.toFile(), Product[].class)) {
                saved.put(product.sku(), product);
            }
            products = Collections.unmodifiableMap(saved);
        }
    }

    public Collection<Product> all() {
        return products.values();
    }

    public Optional<Product> find(String sku) {
        return Optional.ofNullable(products.get(sku));
    }

    public synchronized ProductChanged add(Product product) {
        if (products.containsKey(product.sku())) {
            throw new ConflictException("Product " + product.sku() + " is already in the catalog");
        }
        Product added = product.withVersion(1);
        save(added.sku(), added);
        return new ProductChanged(null, added);
    }

    /** Refuses the change if someone else changed the product after this person read it. */
    public synchronized ProductChanged replace(Product product) {
        Product before = existing(product.sku());
        if (before.version() != product.version()) {
            throw new ConflictException("Product " + product.sku() + " is now at version " + before.version()
                    + ", not " + product.version() + ". Read it again before changing it");
        }
        Product after = product.withVersion(before.version() + 1);
        save(after.sku(), after);
        return new ProductChanged(before, after);
    }

    public synchronized ProductChanged remove(String sku) {
        Product before = existing(sku);
        save(sku, null);
        return new ProductChanged(before, null);
    }

    private Product existing(String sku) {
        return find(sku).orElseThrow(() -> new NotFoundException(sku));
    }

    /** Writes a second file and swaps it in, so a crash halfway cannot damage the saved catalog. */
    private void save(String sku, Product product) {
        Map<String, Product> next = new TreeMap<>(products);
        if (product == null) next.remove(sku);
        else next.put(sku, product);
        try {
            Path draft = file.resolveSibling("catalog.json.new");
            json.writerWithDefaultPrettyPrinter().writeValue(draft.toFile(), next.values());
            Files.move(draft, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException e) {
            throw new UncheckedIOException("Could not save " + file, e);
        }
        products = Collections.unmodifiableMap(next);
    }
}
