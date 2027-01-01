package com.manoj.login.auth;

import static org.junit.jupiter.api.Assertions.*;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;

/** The limit on wrong passwords, with a clock that the test moves. */
class LoginThrottleTest {
    private Instant now = Instant.parse("2026-03-02T09:00:00Z");
    private final LoginThrottle throttle = new LoginThrottle(new Clock() {
        @Override
        public Instant instant() {
            return now;
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }
    });

    @Test
    void stopsTheSixthTryUntilTheWindowEnds() {
        tryTimes(5, "ana@example.com");
        now = now.plus(Duration.ofMinutes(10));
        TooManyTriesException e =
                assertThrows(TooManyTriesException.class, () -> throttle.start("ana@example.com"));
        assertEquals(Duration.ofMinutes(5), e.getWait());

        now = now.plus(Duration.ofMinutes(5));
        tryTimes(5, "ana@example.com");
    }

    @Test
    void theRightPasswordStartsTheCountAgain() {
        tryTimes(4, "ana@example.com");
        throttle.succeeded("ana@example.com");
        tryTimes(5, "ana@example.com");
    }

    @Test
    void oneEmailDoesNotStopAnother() {
        tryTimes(5, "ana@example.com");
        throttle.start("ben@example.com");
        assertThrows(TooManyTriesException.class, () -> throttle.start("ana@example.com"));
    }

    private void tryTimes(int times, String email) {
        for (int i = 0; i < times; i++) throttle.start(email);
    }
}
