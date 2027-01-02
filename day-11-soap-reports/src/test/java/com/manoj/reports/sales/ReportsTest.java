package com.manoj.reports.sales;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.manoj.reports.sales.NoReportException.Reason;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class ReportsTest {
    private static final YearMonth FEBRUARY = YearMonth.of(2026, 2);

    @Test
    void addsUpOnlyThatMonth() throws Exception {
        Reports reports = new Reports(Map.of("Lowell", List.of(
                sale("2026-01-31", "CASE", 9, "19.99"),
                sale("2026-02-01", "CASE", 3, "19.99"),
                sale("2026-02-28", "IP15", 1, "799.99"),
                sale("2026-02-28", "CASE", -1, "19.99"),
                sale("2026-03-01", "CASE", 9, "19.99"),
                sale("2025-02-10", "CASE", 9, "19.99"))));
        assertEquals(new Reports.Month(2, 1, 3, new BigDecimal("839.97"), List.of(
                new Reports.Product("IP15", 1, new BigDecimal("799.99")),
                new Reports.Product("CASE", 2, new BigDecimal("39.98")))), reports.month("Lowell", FEBRUARY));
    }

    @Test
    void storesWithTheSameRevenueShareAPlace() throws Exception {
        Reports reports = new Reports(Map.of(
                "Lowell", List.of(sale("2026-02-01", "CASE", 1, "20")),
                "Boston", List.of(sale("2026-02-01", "CASE", 2, "10.00")),
                "Nashua", List.of(),
                "Salem", List.of(sale("2026-02-01", "CASE", 1, "30.00"))));
        assertEquals(List.of(
                new Reports.Ranked(1, "Salem", new BigDecimal("30.00")),
                new Reports.Ranked(2, "Boston", new BigDecimal("20.00")),
                new Reports.Ranked(2, "Lowell", new BigDecimal("20.00")),
                new Reports.Ranked(4, "Nashua", new BigDecimal("0.00"))), reports.rank(FEBRUARY));
    }

    @Test
    void saysWhyThereIsNoReport() {
        Reports reports = new Reports(Map.of("Lowell", List.of(sale("2026-01-31", "CASE", 1, "19.99"))));
        assertEquals(Reason.UNKNOWN_STORE,
                assertThrows(NoReportException.class, () -> reports.month("Salem", FEBRUARY)).reason());
        assertEquals(Reason.NO_SALES,
                assertThrows(NoReportException.class, () -> reports.month("Lowell", FEBRUARY)).reason());
        assertEquals(Reason.NO_SALES,
                assertThrows(NoReportException.class, () -> reports.rank(FEBRUARY)).reason());
    }

    private static Sale sale(String date, String sku, int quantity, String price) {
        return new Sale(LocalDate.parse(date), sku, quantity, new BigDecimal(price));
    }
}
