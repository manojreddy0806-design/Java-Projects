package com.manoj.orders.web;

import com.manoj.orders.store.CustomerOrder;
import com.manoj.orders.store.OrderStatus;
import java.math.BigDecimal;
import java.time.Instant;

/** One order in a list. It leaves out the lines, so the list does not have to load them. */
record OrderSummary(long id, String customerName, OrderStatus status, Instant placedAt, BigDecimal total) {

    static OrderSummary of(CustomerOrder order) {
        return new OrderSummary(order.getId(), order.getCustomerName(), order.getStatus(),
                order.getPlacedAt(), order.getTotal());
    }
}
