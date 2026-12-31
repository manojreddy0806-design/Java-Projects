package com.manoj.orders.web;

import com.manoj.orders.store.NewOrder;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

/** The JSON for a new order, checked before the store sees it. There is no price in it: the store sets that. */
record OrderForm(
        @NotNull @Pattern(regexp = "[A-Za-z0-9-]{1,40}", message = "must be 1 to 40 letters, digits or dashes")
        String reference,
        @NotBlank @Size(max = 80) @Pattern(regexp = "\\P{Cntrl}*", message = "must be one line of text")
        String customerName,
        @NotBlank @Size(max = 120) @Email String email,
        @NotEmpty @Size(max = 50) List<@NotNull @Valid Item> items) {

    record Item(@NotBlank String sku, @Min(1) @Max(100) int quantity) {}

    /** Adds up items with the same sku. */
    NewOrder toNewOrder() {
        Map<String, Integer> quantities = new TreeMap<>();
        items.forEach(item -> quantities.merge(item.sku(), item.quantity(), Integer::sum));
        return new NewOrder(reference, customerName.strip(), cleanEmail(email), quantities);
    }

    static String cleanEmail(String email) {
        return email.strip().toLowerCase(Locale.ROOT);
    }
}
