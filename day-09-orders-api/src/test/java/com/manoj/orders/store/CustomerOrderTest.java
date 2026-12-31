package com.manoj.orders.store;

import static org.junit.jupiter.api.Assertions.*;

import java.math.BigDecimal;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** The rules of one order, without Spring or a database. */
class CustomerOrderTest {
    private final Product phone = new Product("IP15", "iPhone 15", new BigDecimal("699.00"), 3);
    private final Product cover = new Product("CASE", "Clear case", new BigDecimal("19.99"), 10);
    private final CustomerOrder order =
            new CustomerOrder(new NewOrder("web-1", "Ana Silva", "ana@example.com", Map.of()));

    @Test
    void addingTakesStockAndAddsUpTheTotal() {
        order.add(phone, 1);
        order.add(cover, 3);
        assertEquals(new BigDecimal("758.97"), order.getTotal());
        assertEquals(2, phone.getStock());
        assertEquals(7, cover.getStock());
    }

    @Test
    void cannotTakeMoreThanIsLeft() {
        ConflictException e = assertThrows(ConflictException.class, () -> order.add(phone, 4));
        assertEquals("Only 3 of IP15 left, not 4", e.getMessage());
        assertEquals(3, phone.getStock());
        assertTrue(order.getLines().isEmpty());
    }

    @Test
    void movesFromPlacedToPackedToShipped() {
        assertThrows(ConflictException.class, () -> order.moveTo(OrderStatus.SHIPPED));
        order.moveTo(OrderStatus.PACKED);
        order.moveTo(OrderStatus.SHIPPED);
        for (OrderStatus next : OrderStatus.values()) {
            assertThrows(ConflictException.class, () -> order.moveTo(next));
        }
    }

    @Test
    void cancelledIsFinal() {
        order.moveTo(OrderStatus.CANCELLED);
        for (OrderStatus next : OrderStatus.values()) {
            assertThrows(ConflictException.class, () -> order.moveTo(next));
        }
    }
}
