package com.manoj.login.auth;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Component;

/**
 * Stops password guessing: 5 tries for one email in 15 minutes. It counts emails that have no account too,
 * so being stopped does not reveal that an account exists.
 */
@Component
public class LoginThrottle {
    static final int LIMIT = 5;
    static final Duration WINDOW = Duration.ofMinutes(15);

    private record Tries(int count, Instant until) {}

    private final Map<String, Tries> tries = new ConcurrentHashMap<>();
    private final Clock clock;

    public LoginThrottle(Clock clock) {
        this.clock = clock;
    }

    /** Counts a try before the password is checked, so guesses sent all at once are counted too. */
    public void start(String email) {
        Instant now = clock.instant();
        tries.values().removeIf(old -> !now.isBefore(old.until()));
        Tries mine = tries.merge(email, new Tries(1, now.plus(WINDOW)),
                (old, first) -> new Tries(old.count() + 1, old.until()));
        if (mine.count() > LIMIT) {
            throw new TooManyTriesException(Duration.between(now, mine.until()));
        }
    }

    /** The password was right, so the earlier tries were only typing mistakes. */
    public void succeeded(String email) {
        tries.remove(email);
    }
}
