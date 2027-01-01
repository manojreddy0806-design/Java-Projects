package com.manoj.login.web;

import com.manoj.login.auth.Account;
import com.manoj.login.auth.Role;

/** An account as JSON, without the password hash. */
record AccountView(long id, String email, String name, Role role, boolean active) {
    static AccountView of(Account account) {
        return new AccountView(account.id(), account.email(), account.name(), account.role(), account.active());
    }
}
