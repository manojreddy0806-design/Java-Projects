package com.manoj.repairs;

import static org.junit.jupiter.api.Assertions.*;

import java.math.BigDecimal;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class TicketFormTest {
    @Test
    void aGoodFormHasNoErrorsAndLosesOuterSpaces() {
        TicketForm form = new TicketForm(" Ana Silva ", "(978) 555-0142", "iPhone 15", "Cracked screen", "89.99");
        assertEquals(Set.of(), form.errors().keySet());
        assertEquals("Ana Silva", form.customer());
        assertEquals(new BigDecimal("89.99"), form.quoteAmount());
    }

    @Test
    void missingFieldsAreAllReportedAtOnce() {
        TicketForm form = new TicketForm(null, null, "  ", null, null);
        assertEquals(Set.of("customer", "phone", "device", "problem", "quote"), form.errors().keySet());
    }

    @Test
    void textMustFitItsColumn() {
        assertEquals(Set.of(), form("a".repeat(80), "9785550142", "1").errors().keySet());
        assertEquals(Set.of("customer"), form("a".repeat(81), "9785550142", "1").errors().keySet());
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "89", "89.9", "9999.99"})
    void acceptsPrices(String quote) {
        assertEquals(Set.of(), form("Ana", "9785550142", quote).errors().keySet());
    }

    @ParameterizedTest
    @ValueSource(strings = {"-5", "free", "10000", "1.999", "1e3", "$89", "89,99"})
    void refusesOtherPrices(String quote) {
        assertEquals(Set.of("quote"), form("Ana", "9785550142", quote).errors().keySet());
    }

    @ParameterizedTest
    @ValueSource(strings = {"555", "call the shop", "-------", "+1 978 555 0142 000000"})
    void refusesPhoneNumbersNobodyCouldCall(String phone) {
        assertEquals(Set.of("phone"), form("Ana", phone, "1").errors().keySet());
    }

    private static TicketForm form(String customer, String phone, String quote) {
        return new TicketForm(customer, phone, "iPhone 15", "Cracked screen", quote);
    }
}
