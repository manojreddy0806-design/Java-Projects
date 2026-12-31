package com.manoj.orders.store;

/** Where an order is. It moves from placed to packed to shipped, and can be cancelled until it ships. */
public enum OrderStatus {
    PLACED, PACKED, SHIPPED, CANCELLED;

    boolean canBecome(OrderStatus next) {
        return switch (this) {
            case PLACED -> next == PACKED || next == CANCELLED;
            case PACKED -> next == SHIPPED || next == CANCELLED;
            case SHIPPED, CANCELLED -> false;
        };
    }
}
