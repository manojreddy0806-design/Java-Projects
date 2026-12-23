package com.manoj.inventory;

import java.io.IOException;
import java.io.ObjectInputFilter;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/** Saves and loads an inventory with Java serialization. */
public class InventoryStore {
    // Deserializing unknown classes is a security hole, so only the types we expect are allowed.
    private static final ObjectInputFilter ALLOWED =
            ObjectInputFilter.Config.createFilter("com.manoj.inventory.*;java.lang.*;java.util.*;!*");

    private final Path file;

    public InventoryStore(Path file) { this.file = file; }

    public Inventory load() throws IOException {
        if (Files.notExists(file)) return new Inventory();
        try (ObjectInputStream in = new ObjectInputStream(Files.newInputStream(file))) {
            in.setObjectInputFilter(ALLOWED);
            return (Inventory) in.readObject();
        } catch (ClassNotFoundException e) {
            throw new IOException("Not an inventory file: " + file, e);
        }
    }

    /** Writes to a temp file first, so a crash mid-save cannot corrupt the real one. */
    public void save(Inventory inventory) throws IOException {
        Path temp = file.resolveSibling(file.getFileName() + ".tmp");
        try (ObjectOutputStream out = new ObjectOutputStream(Files.newOutputStream(temp))) {
            synchronized (inventory) {
                out.writeObject(inventory);
            }
        }
        Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
    }
}
