package com.manoj.orders.store;

/** The request does not fit what is in the store now. The message is written for the person who sent it. */
public class ConflictException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    public ConflictException(String message) {
        super(message);
    }
}
