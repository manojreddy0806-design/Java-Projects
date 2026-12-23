package com.manoj.inventory;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.util.Scanner;

/** Command line front end. Type "help" to see the commands. */
public class App {
    private static final String HELP = """
            add <sku> <price> <reorderLevel> <name>   add a product, e.g. add IP15 799.99 3 iPhone 15
            receive <sku> <quantity>                  stock arrived
            sell <sku> <quantity>                     stock sold
            stock <sku>                               units on hand
            report                                    low stock, best sellers, total value
            quit                                      save and exit""";

    public static void main(String[] args) throws IOException {
        InventoryStore store = new InventoryStore(Path.of(args.length > 0 ? args[0] : "inventory.ser"));
        Inventory inventory = store.load();
        System.out.println("Inventory ledger. Type help for commands.");

        try (Scanner in = new Scanner(System.in)) {
            while (in.hasNextLine()) {
                String line = in.nextLine().trim();
                if (line.equals("quit")) break;
                if (line.isEmpty()) continue;
                try {
                    System.out.println(run(inventory, line));
                    store.save(inventory);
                } catch (InventoryException | IllegalArgumentException | ArithmeticException e) {
                    System.out.println("Error: " + e.getMessage());
                }
            }
        }
    }

    static String run(Inventory inventory, String line) {
        String[] p = line.split("\\s+", 5);
        switch (p[0]) {
            case "help":
                return HELP;
            case "add":
                need(p, 5);
                long cents = new BigDecimal(p[2]).movePointRight(2).longValueExact();
                inventory.add(new Product(p[1], p[4], cents, Integer.parseInt(p[3])));
                return "Added " + p[4];
            case "receive":
                need(p, 3);
                inventory.receive(p[1], Integer.parseInt(p[2]));
                return p[1] + " now has " + inventory.stockOf(p[1]);
            case "sell":
                need(p, 3);
                inventory.sell(p[1], Integer.parseInt(p[2]));
                return p[1] + " now has " + inventory.stockOf(p[1]);
            case "stock":
                need(p, 2);
                return p[1] + " has " + inventory.stockOf(p[1]);
            case "report":
                return "Low stock:    " + inventory.lowStock().stream().map(Product::name).toList()
                        + "\nBest sellers: " + inventory.bestSellers(5)
                        + "\nStock value:  $" + BigDecimal.valueOf(inventory.stockValueCents(), 2);
            default:
                throw new IllegalArgumentException("unknown command, type help");
        }
    }

    private static void need(String[] parts, int count) {
        if (parts.length < count) throw new IllegalArgumentException("missing values, type help");
    }
}
