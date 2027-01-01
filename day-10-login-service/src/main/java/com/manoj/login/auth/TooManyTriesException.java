package com.manoj.login.auth;

import java.time.Duration;

/** Too many wrong passwords for one email. */
public class TooManyTriesException extends RuntimeException {
    private final Duration wait;

    public TooManyTriesException(Duration wait) {
        super("Too many tries. Wait a while before trying again");
        this.wait = wait;
    }

    public Duration getWait() {
        return wait;
    }
}
