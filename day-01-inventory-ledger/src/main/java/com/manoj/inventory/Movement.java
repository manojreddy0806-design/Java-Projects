package com.manoj.inventory;

import java.io.Serializable;

/** One line in the ledger. Lines are only ever added, never edited. */
public record Movement(String sku, Type type, int quantity) implements Serializable {

    public enum Type {
        RECEIVED(+1), SOLD(-1), RETURNED(+1);

        private final int sign;

        Type(int sign) { this.sign = sign; }
    }

    public Movement {
        if (quantity <= 0) throw new IllegalArgumentException("quantity must be positive");
    }

    /** How this line changes stock: positive when received, negative when sold. */
    public int stockChange() {
        return type.sign * quantity;
    }
}
