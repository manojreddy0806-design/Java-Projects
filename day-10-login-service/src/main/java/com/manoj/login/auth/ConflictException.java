package com.manoj.login.auth;

/** The request is fine, but it does not fit what is already there. */
public class ConflictException extends RuntimeException {
    public ConflictException(String reason) {
        super(reason);
    }
}
