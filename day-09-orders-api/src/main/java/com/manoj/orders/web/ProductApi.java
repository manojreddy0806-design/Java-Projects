package com.manoj.orders.web;

import com.manoj.orders.store.ProductRepository;
import java.math.BigDecimal;
import java.util.List;
import org.springframework.data.domain.Sort;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** Shows what can be ordered and how many are left. */
@RestController
class ProductApi {
    private final ProductRepository products;

    ProductApi(ProductRepository products) {
        this.products = products;
    }

    record ProductView(String sku, String name, BigDecimal price, int stock) {}

    @GetMapping("/api/products")
    List<ProductView> all() {
        return products.findAll(Sort.by("sku")).stream()
                .map(p -> new ProductView(p.getSku(), p.getName(), p.getPrice(), p.getStock()))
                .toList();
    }
}
