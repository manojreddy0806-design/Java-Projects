package com.manoj.timetrack;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;

/** An amount in dollars and whole cents. */
public record Money(BigDecimal amount) {
    private static final BigDecimal SECONDS_PER_HOUR = BigDecimal.valueOf(3600);

    public Money {
        if (amount.signum() < 0) throw new TimeTrackException("An amount cannot be negative: " + amount);
        amount = amount.setScale(2, RoundingMode.HALF_UP);
    }

    public static Money of(String amount) {
        return new Money(new BigDecimal(amount));
    }

    public Money plus(Money other) {
        return new Money(amount.add(other.amount));
    }

    /** Treats this amount as an hourly rate. Multiplies before dividing, so only the result is rounded. */
    public Money forTime(Duration time) {
        BigDecimal seconds = BigDecimal.valueOf(time.toSeconds());
        return new Money(amount.multiply(seconds).divide(SECONDS_PER_HOUR, 2, RoundingMode.HALF_UP));
    }

    @Override
    public String toString() {
        return "$" + amount;
    }
}
