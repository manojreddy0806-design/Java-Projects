package com.manoj.repairs;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;

/** What someone typed into the new ticket form. It stays as text, so a wrong form can be shown again unchanged. */
public record TicketForm(String customer, String phone, String device, String problem, String quote) {
    static final TicketForm EMPTY = new TicketForm("", "", "", "", "");

    public TicketForm {
        customer = clean(customer);
        phone = clean(phone);
        device = clean(device);
        problem = clean(problem);
        quote = clean(quote);
    }

    /** Field name to message. Empty when the form can be saved. */
    public Map<String, String> errors() {
        Map<String, String> errors = new LinkedHashMap<>();
        checkText(errors, "customer", customer, 80);
        checkText(errors, "device", device, 80);
        checkText(errors, "problem", problem, 500);
        if (!phone.matches("\\+?[0-9() .-]{7,19}") || phone.replaceAll("[^0-9]", "").length() < 7) {
            errors.put("phone", "Enter a phone number with at least 7 digits");
        }
        if (!quote.matches("[0-9]{1,4}(\\.[0-9]{1,2})?")) {
            errors.put("quote", "Enter a price like 89 or 89.99, up to 9999.99");
        }
        return errors;
    }

    /** Only call this on a form without errors. */
    BigDecimal quoteAmount() {
        return new BigDecimal(quote);
    }

    private static void checkText(Map<String, String> errors, String field, String value, int max) {
        if (value.isEmpty()) {
            errors.put(field, "This is required");
        } else if (value.length() > max) {
            errors.put(field, "Use " + max + " characters or fewer");
        }
    }

    /** A field missing from the request counts as empty. */
    private static String clean(String value) {
        return value == null ? "" : value.strip();
    }
}
