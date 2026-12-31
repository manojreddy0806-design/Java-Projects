package com.manoj.orders.store;

import java.util.Map;

/**
 * What a customer asked for. The shop that sends it picks the reference, and uses the same one
 * when it sends the order again. The quantities are by sku.
 */
public record NewOrder(String reference, String customerName, String email, Map<String, Integer> quantities) {}
