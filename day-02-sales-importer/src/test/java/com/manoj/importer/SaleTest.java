package com.manoj.importer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class SaleTest {
    @Test
    void readsAGoodLine() {
        Sale sale = Sale.parse("A1, Lowell ,2026-01-05,IP15,2,799.99");
        assertEquals(new Sale("A1", "Lowell", LocalDate.of(2026, 1, 5), "IP15", 2, 79_999), sale);
        assertEquals(159_998, sale.totalCents());
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
        "A1,Lowell,2026-01-05,IP15,2          | expected 6 columns, found 5",
        ",Lowell,2026-01-05,IP15,2,799.99     | sale id is missing",
        "A1,Lowell,01/05/2026,IP15,2,799.99   | date must look like 2026-01-31",
        "A1,Lowell,2026-02-30,IP15,2,799.99   | date must look like 2026-01-31",
        "A1,Lowell,2026-01-05,IP15,two,799.99 | quantity or price is not a number",
        "A1,Lowell,2026-01-05,IP15,0,799.99   | quantity must be 1 to 1000",
        "A1,Lowell,2026-01-05,IP15,1,9.999    | price must be in whole cents",
        "A1,Lowell,2026-01-05,IP15,1,-5       | price is out of range",
        "A1,Lowell,2026-01-05,IP15,1,99999    | price is out of range"
    })
    void explainsWhatIsWrongWithABadLine(String line, String reason) {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> Sale.parse(line));
        assertEquals(reason, e.getMessage());
    }
}
