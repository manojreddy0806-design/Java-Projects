package com.manoj.login.auth;

/** A new password does not follow the rules. */
public class WeakPasswordException extends RuntimeException {
    public WeakPasswordException(String reason) {
        super(reason);
    }
}
