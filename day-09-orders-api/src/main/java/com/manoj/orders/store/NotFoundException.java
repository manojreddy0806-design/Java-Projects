package com.manoj.orders.store;

public class NotFoundException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    public NotFoundException(long orderId) {
        super("There is no order " + orderId);
    }
}
