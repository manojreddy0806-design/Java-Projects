package com.manoj.catalog.products;

public class NotFoundException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    public NotFoundException(String sku) {
        super("There is no product " + sku);
    }
}
