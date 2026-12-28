package com.manoj.repairs;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** One phone left for repair. */
public record Ticket(int id, String customer, String phone, String device, String problem,
                     BigDecimal quote, Status status, LocalDateTime openedAt) {

    /** JSTL cannot format java.time dates, so the ticket does it. */
    public String opened() {
        return StatusChange.TIME.format(openedAt);
    }
}
