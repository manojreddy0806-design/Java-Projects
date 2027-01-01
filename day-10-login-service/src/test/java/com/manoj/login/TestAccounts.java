package com.manoj.login;

import com.manoj.login.auth.AccountService;
import com.manoj.login.auth.LoginThrottle;
import com.manoj.login.auth.Role;
import org.springframework.boot.test.context.TestComponent;
import org.springframework.jdbc.core.JdbcTemplate;

/** Starts each test with one manager and one member of staff, both logged out. */
@TestComponent
public class TestAccounts {
    public static final String PASSWORD = "correct horse battery";

    private final JdbcTemplate sql;
    private final AccountService accounts;
    private final LoginThrottle throttle;

    public TestAccounts(JdbcTemplate sql, AccountService accounts, LoginThrottle throttle) {
        this.sql = sql;
        this.accounts = accounts;
        this.throttle = throttle;
    }

    public void reset() {
        sql.execute("DELETE FROM sessions");
        sql.execute("DELETE FROM accounts");
        sql.execute("ALTER TABLE accounts ALTER COLUMN id RESTART WITH 1");
        accounts.add("mia@example.com", "Mia Chen", PASSWORD, Role.MANAGER);
        accounts.add("ana@example.com", "Ana Silva", PASSWORD, Role.STAFF);
        throttle.succeeded("mia@example.com");
        throttle.succeeded("ana@example.com");
    }

    public int sessions() {
        return sql.queryForObject("SELECT count(*) FROM sessions", Integer.class);
    }
}
