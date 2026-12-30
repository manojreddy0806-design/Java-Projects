package com.manoj.catalog.products;

/** The change does not fit what is in the catalog now. The message is written for the person making it. */
public class ConflictException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    public ConflictException(String message) {
        super(message);
    }
}
