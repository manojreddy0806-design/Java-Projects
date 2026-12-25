package com.manoj.storedb;

/** A business rule was broken, such as selling more than is in stock. */
public class StoreException extends RuntimeException {
    public StoreException(String message) { super(message); }
}
