package com.manoj.timetrack;

import java.time.Duration;

/** Goes to the closest block, and up when it is exactly half way. */
public record RoundNearest(int minutes) implements RoundingRule {

    public RoundNearest {
        if (minutes <= 0) throw new TimeTrackException("A block must be at least 1 minute");
    }

    @Override
    public Duration round(Duration worked) {
        long block = minutes * 60L;
        return Duration.ofSeconds((worked.toSeconds() + block / 2) / block * block);
    }
}
