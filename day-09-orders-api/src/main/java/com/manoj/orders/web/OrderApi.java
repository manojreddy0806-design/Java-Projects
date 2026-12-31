package com.manoj.orders.web;

import com.manoj.orders.store.OrderService;
import com.manoj.orders.store.OrderService.Placed;
import com.manoj.orders.store.OrderStatus;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.net.URI;
import org.springframework.data.web.PagedModel;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.util.UriComponentsBuilder;

@RestController
@RequestMapping("/api/orders")
class OrderApi {
    private final OrderService orders;

    OrderApi(OrderService orders) {
        this.orders = orders;
    }

    record StatusForm(@NotNull OrderStatus status) {}

    /** Answers 201 for a new order, and 200 with the first order when the same one is sent again. */
    @PostMapping
    ResponseEntity<OrderView> place(@Valid @RequestBody OrderForm form, UriComponentsBuilder address) {
        Placed placed = orders.place(form.toNewOrder());
        OrderView view = OrderView.of(placed.order());
        if (!placed.isNew()) return ResponseEntity.ok(view);
        URI location = address.path("/api/orders/{id}").buildAndExpand(view.id()).toUri();
        return ResponseEntity.created(location).body(view);
    }

    @GetMapping
    PagedModel<OrderSummary> list(@RequestParam(required = false) OrderStatus status,
                                  @RequestParam(required = false) String email,
                                  @RequestParam(defaultValue = "0") @Min(0) @Max(100_000) int page,
                                  @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        String customer = email == null || email.isBlank() ? null : OrderForm.cleanEmail(email);
        return new PagedModel<>(orders.list(status, customer, page, size).map(OrderSummary::of));
    }

    @GetMapping("/{id}")
    OrderView find(@PathVariable long id) {
        return OrderView.of(orders.find(id));
    }

    @PutMapping("/{id}/status")
    OrderView changeStatus(@PathVariable long id, @Valid @RequestBody StatusForm form) {
        return OrderView.of(orders.changeStatus(id, form.status()));
    }
}
