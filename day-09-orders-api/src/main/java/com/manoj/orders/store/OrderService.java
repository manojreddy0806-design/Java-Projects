package com.manoj.orders.store;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** The rules for orders. Each method is one transaction: all of it is saved, or none of it. */
@Service
public class OrderService {
    private final OrderRepository orders;
    private final ProductRepository products;

    public OrderService(OrderRepository orders, ProductRepository products) {
        this.orders = orders;
        this.products = products;
    }

    /** An order, and whether this request made it or it was already there. */
    public record Placed(CustomerOrder order, boolean isNew) {}

    @Transactional
    public Placed place(NewOrder request) {
        // Lock first. If the same order is sent twice at once, the second one waits here and then finds the first.
        Map<String, Product> locked = products.lock(request.quantities().keySet()).stream()
                .collect(Collectors.toMap(Product::getSku, Function.identity()));

        Optional<CustomerOrder> earlier = orders.findWithLinesByReference(request.reference());
        if (earlier.isPresent()) {
            if (!earlier.get().cameFrom(request)) {
                throw new ConflictException("Reference " + request.reference() + " belongs to a different order");
            }
            return new Placed(earlier.get(), false);
        }

        CustomerOrder order = new CustomerOrder(request);
        request.quantities().forEach((sku, quantity) -> {
            Product product = locked.get(sku);
            if (product == null) throw new ConflictException("There is no product " + sku);
            order.add(product, quantity);
        });
        return new Placed(orders.save(order), true);
    }

    @Transactional
    public CustomerOrder changeStatus(long id, OrderStatus next) {
        CustomerOrder order = load(id);
        order.moveTo(next);
        if (next == OrderStatus.CANCELLED) {
            order.getLines().stream()
                    .sorted(Comparator.comparing(line -> line.getProduct().getSku())) // the same order as lock()
                    .forEach(line -> products.putBack(line.getProduct().getSku(), line.getQuantity()));
        }
        return order;
    }

    @Transactional(readOnly = true)
    public CustomerOrder find(long id) {
        return load(id);
    }

    /** One page of orders, newest first. A filter that is null is left out of the query. */
    @Transactional(readOnly = true)
    public Page<CustomerOrder> list(OrderStatus status, String email, int page, int size) {
        List<Specification<CustomerOrder>> filters = new ArrayList<>();
        if (status != null) filters.add((order, query, sql) -> sql.equal(order.get("status"), status));
        if (email != null) filters.add((order, query, sql) -> sql.equal(order.get("email"), email));
        return orders.findAll(Specification.allOf(filters),
                PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "id")));
    }

    private CustomerOrder load(long id) {
        return orders.findWithLinesById(id).orElseThrow(() -> new NotFoundException(id));
    }
}
