package com.manoj.login.auth;

/** The refresh token is old, expired or made up, or the account was switched off. */
public class SessionEndedException extends RuntimeException {
    public SessionEndedException() {
        super("This session has ended. Log in again");
    }
}
