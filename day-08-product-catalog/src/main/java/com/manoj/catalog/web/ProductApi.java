package com.manoj.catalog.web;

import com.manoj.catalog.products.Catalog;
import com.manoj.catalog.products.Category;
import com.manoj.catalog.products.Offer;
import com.manoj.catalog.products.Product;
import com.manoj.catalog.products.Search;
import com.manoj.catalog.products.Sort;
import jakarta.validation.Valid;
import java.math.BigDecimal;
import java.net.URI;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.util.UriComponentsBuilder;

/** The catalog as JSON. Staff programs change products here. */
@RestController
@RequestMapping("/api/products")
class ProductApi {
    private final Catalog catalog;

    ProductApi(Catalog catalog) {
        this.catalog = catalog;
    }

    @GetMapping
    List<Offer> search(@RequestParam(required = false) String q,
                       @RequestParam(required = false) Category category,
                       @RequestParam(required = false) BigDecimal max,
                       @RequestParam(defaultValue = "name") Sort sort) {
        return catalog.search(new Search(q, category, max, sort));
    }

    @GetMapping("/{sku}")
    Offer find(@PathVariable String sku) {
        return catalog.find(sku);
    }

    @PostMapping
    ResponseEntity<Product> add(@Valid @RequestBody ProductForm form, UriComponentsBuilder address) {
        Product added = catalog.add(form.toProduct());
        URI location = address.path("/api/products/{sku}").buildAndExpand(added.sku()).toUri();
        return ResponseEntity.created(location).body(added);
    }

    @PutMapping("/{sku}")
    Product replace(@PathVariable String sku, @Valid @RequestBody ProductForm form) {
        if (!sku.equals(form.sku())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The sku in the address and in the JSON differ");
        }
        return catalog.replace(form.toProduct());
    }

    @DeleteMapping("/{sku}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void remove(@PathVariable String sku) {
        catalog.remove(sku);
    }
}
