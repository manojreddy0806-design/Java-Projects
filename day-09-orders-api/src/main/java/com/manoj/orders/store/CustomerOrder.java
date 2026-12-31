package com.manoj.orders.store;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** An order and its lines. Not called Order, because that is a word in SQL and JPQL. */
@Entity
@Table(name = "orders")
public class CustomerOrder {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String reference;
    private String customerName;
    private String email;

    @Enumerated(EnumType.STRING)
    private OrderStatus status = OrderStatus.PLACED;

    private BigDecimal total = BigDecimal.ZERO;
    private Instant placedAt = Instant.now().truncatedTo(ChronoUnit.SECONDS);

    /** Hibernate checks this on every update, so only one of two changes at the same moment is saved. */
    @Version
    private int version;

    @OneToMany(mappedBy = "order", cascade = CascadeType.PERSIST)
    @OrderBy("id")
    private List<OrderLine> lines = new ArrayList<>();

    protected CustomerOrder() {} // for Hibernate

    CustomerOrder(NewOrder from) {
        reference = from.reference();
        customerName = from.customerName();
        email = from.email();
    }

    /** Takes the product out of stock and adds it at today's price. */
    void add(Product product, int quantity) {
        product.take(quantity);
        OrderLine line = new OrderLine(this, product, quantity);
        lines.add(line);
        total = total.add(line.total());
    }

    void moveTo(OrderStatus next) {
        if (!status.canBecome(next)) {
            throw new ConflictException("Order " + id + " is " + status + " and cannot become " + next);
        }
        status = next;
    }

    /** True when this order was made from the same request. */
    boolean cameFrom(NewOrder request) {
        Map<String, Integer> quantities = new TreeMap<>();
        lines.forEach(line -> quantities.put(line.getProduct().getSku(), line.getQuantity()));
        return customerName.equals(request.customerName())
                && email.equals(request.email())
                && quantities.equals(request.quantities());
    }

    public Long getId() {
        return id;
    }

    public String getReference() {
        return reference;
    }

    public String getCustomerName() {
        return customerName;
    }

    public String getEmail() {
        return email;
    }

    public OrderStatus getStatus() {
        return status;
    }

    public BigDecimal getTotal() {
        return total;
    }

    public Instant getPlacedAt() {
        return placedAt;
    }

    public List<OrderLine> getLines() {
        return List.copyOf(lines);
    }
}
