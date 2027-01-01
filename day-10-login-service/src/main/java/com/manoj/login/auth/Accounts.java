package com.manoj.login.auth;

import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Repository;

/** Reads and writes the accounts table. */
@Repository
public class Accounts {
    private static final RowMapper<Account> ROW = (row, number) -> new Account(
            row.getLong("id"), row.getString("email"), row.getString("name"), row.getString("password_hash"),
            Role.valueOf(row.getString("role")), row.getBoolean("active"));

    private final JdbcClient sql;

    public Accounts(JdbcClient sql) {
        this.sql = sql;
    }

    /** An account that is switched off is not found, so logging in to it looks like a wrong email. */
    public Optional<Account> findActive(String email) {
        return sql.sql("SELECT * FROM accounts WHERE email = ? AND active").param(email).query(ROW).optional();
    }

    public Optional<Account> findActive(long id) {
        return sql.sql("SELECT * FROM accounts WHERE id = ? AND active").param(id).query(ROW).optional();
    }

    public List<Account> all() {
        return sql.sql("SELECT * FROM accounts ORDER BY email").query(ROW).list();
    }

    Account add(String email, String name, String passwordHash, Role role) {
        GeneratedKeyHolder id = new GeneratedKeyHolder();
        sql.sql("INSERT INTO accounts (email, name, password_hash, role, active) VALUES (?, ?, ?, ?, TRUE)")
                .params(email, name, passwordHash, role.name())
                .update(id, "id");
        return new Account(id.getKey().longValue(), email, name, passwordHash, role, true);
    }

    void setPassword(long id, String passwordHash) {
        sql.sql("UPDATE accounts SET password_hash = ? WHERE id = ?").params(passwordHash, id).update();
    }

    /** False when there is no such account. */
    boolean setActive(long id, boolean active) {
        return sql.sql("UPDATE accounts SET active = ? WHERE id = ?").params(active, id).update() == 1;
    }
}
