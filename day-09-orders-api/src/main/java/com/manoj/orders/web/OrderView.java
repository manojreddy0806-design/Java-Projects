package com.manoj.orders.web;

import com.manoj.orders.store.CustomerOrder;
import com.manoj.orders.store.OrderLine;
import com.manoj.orders.store.OrderStatus;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/** One order as JSON, with its lines. */
record OrderView(long id, String reference, String customerName, String email, OrderStatus status,
                 Instant placedAt, BigDecimal total, List<Line> lines) {

    record Line(String sku, String name, int quantity, BigDecimal unitPrice) {
        static Line of(OrderLine line) {
            return new Line(line.getProduct().getSku(), line.getProduct().getName(),
                    line.getQuantity(), line.getUnitPrice());
        }
    }

    static OrderView of(CustomerOrder order) {
        return new OrderView(order.getId(), order.getReference(), order.getCustomerName(), order.getEmail(),
                order.getStatus(), order.getPlacedAt(), order.getTotal(),
                order.getLines().stream().map(Line::of).toList());
    }
}
