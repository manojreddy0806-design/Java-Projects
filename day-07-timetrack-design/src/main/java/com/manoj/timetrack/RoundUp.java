package com.manoj.timetrack;

import java.time.Duration;

/** Every block that was started is paid in full. */
public record RoundUp(int minutes) implements RoundingRule {

    public RoundUp {
        if (minutes <= 0) throw new TimeTrackException("A block must be at least 1 minute");
    }

    @Override
    public Duration round(Duration worked) {
        long block = minutes * 60L;
        return Duration.ofSeconds((worked.toSeconds() + block - 1) / block * block);
    }
}
