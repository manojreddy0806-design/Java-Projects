package com.manoj.login.auth;

import jakarta.annotation.PostConstruct;
import java.util.Locale;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** Only managers can add accounts, so the first one comes from the settings. There is no default password. */
@Component
class FirstManager {
    private final AccountService accounts;
    private final String email;
    private final String password;

    FirstManager(AccountService accounts,
                 @Value("${login.first-manager.email}") String email,
                 @Value("${login.first-manager.password}") String password) {
        this.accounts = accounts;
        this.email = email;
        this.password = password;
    }

    /** Runs before the service starts to answer. */
    @PostConstruct
    void add() {
        if (!accounts.all().isEmpty()) return;
        if (email.isBlank() || password.isBlank()) {
            throw new IllegalStateException(
                    "There are no accounts yet. Set MANAGER_EMAIL and MANAGER_PASSWORD to make the first one");
        }
        accounts.add(email.strip().toLowerCase(Locale.ROOT), "Manager", password, Role.MANAGER);
    }
}
