package com.manoj.orders.store;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;

@Entity
@Table(name = "products")
public class Product {
    @Id
    private String sku;
    private String name;
    private BigDecimal price;
    private int stock;

    protected Product() {} // for Hibernate

    public Product(String sku, String name, BigDecimal price, int stock) {
        this.sku = sku;
        this.name = name;
        this.price = price;
        this.stock = stock;
    }

    /** Hibernate saves the new stock when the transaction ends. */
    void take(int quantity) {
        if (quantity > stock) {
            throw new ConflictException("Only " + stock + " of " + sku + " left, not " + quantity);
        }
        stock -= quantity;
    }

    public String getSku() {
        return sku;
    }

    public String getName() {
        return name;
    }

    public BigDecimal getPrice() {
        return price;
    }

    public int getStock() {
        return stock;
    }
}
