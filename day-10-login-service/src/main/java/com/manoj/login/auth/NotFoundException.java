package com.manoj.login.auth;

/** There is no account with this id. */
public class NotFoundException extends RuntimeException {
    public NotFoundException(long id) {
        super("There is no account " + id);
    }
}
