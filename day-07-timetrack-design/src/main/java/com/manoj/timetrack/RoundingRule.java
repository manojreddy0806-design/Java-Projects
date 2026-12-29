package com.manoj.timetrack;

import java.time.Duration;

/** How a company turns the time someone worked into the time a client pays for. */
public interface RoundingRule {
    Duration round(Duration worked);
}
