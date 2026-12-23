package com.manoj.inventory;

/** A business rule was broken, such as selling more than is in stock. */
public class InventoryException extends RuntimeException {
    public InventoryException(String message) { super(message); }
}
