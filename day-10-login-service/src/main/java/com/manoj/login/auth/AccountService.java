package com.manoj.login.auth;

import java.util.List;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** What a manager can do with accounts. */
@Service
public class AccountService {
    private final Accounts accounts;
    private final Sessions sessions;
    private final Passwords passwords;

    AccountService(Accounts accounts, Sessions sessions, Passwords passwords) {
        this.accounts = accounts;
        this.sessions = sessions;
        this.passwords = passwords;
    }

    public List<Account> all() {
        return accounts.all();
    }

    public Account add(String email, String name, String password, Role role) {
        try {
            return accounts.add(email, name, passwords.hash(password), role);
        } catch (DuplicateKeyException e) {
            throw new ConflictException(email + " already has an account");
        }
    }

    /** Switching an account off also ends its sessions. Both happen, or neither. */
    @Transactional
    public void setActive(long id, boolean active, long managerId) {
        if (id == managerId && !active) {
            throw new ConflictException("You cannot switch off your own account");
        }
        if (!accounts.setActive(id, active)) throw new NotFoundException(id);
        if (!active) sessions.closeAll(id);
    }
}
