package com.manoj.monthend;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.List;

/** One store's closed month. previousRevenue is null when the month before was never closed. */
public record MonthReport(String store, YearMonth month, int salesCount, BigDecimal revenue, BigDecimal expenses,
                          BigDecimal commission, BigDecimal profit, BigDecimal previousRevenue,
                          List<StaffLine> staff) {
    public record StaffLine(String name, BigDecimal sales, BigDecimal commission) {}
}
