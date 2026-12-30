package com.manoj.catalog.web;

import com.manoj.catalog.products.Category;
import com.manoj.catalog.products.Product;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

/**
 * The JSON that staff send, checked before it becomes a Product. It has the same fields as a
 * Product, so staff can read one, edit it and send it back. A new product needs no version.
 */
record ProductForm(
        @NotNull @Pattern(regexp = "[A-Z0-9-]{3,20}", message = "must be 3 to 20 capital letters, digits or dashes")
        String sku,
        @NotBlank @Size(max = 80) String name,
        @NotNull Category category,
        @NotNull @DecimalMin("0.01") @Digits(integer = 5, fraction = 2) BigDecimal price,
        boolean clearance,
        int version) {

    Product toProduct() {
        return new Product(sku, name.strip(), category, price.setScale(2), clearance, version);
    }
}
