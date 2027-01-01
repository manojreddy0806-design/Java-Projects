package com.manoj.login.auth;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.util.Base64;
import java.util.HexFormat;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/**
 * Keeps people logged in with refresh tokens. A token is the session id, a dot and a random secret.
 * It works once: using it replaces the secret, and using an old one ends the session.
 */
@Repository
class Sessions {
    private static final Duration LIFETIME = Duration.ofDays(14);
    private static final Logger log = LoggerFactory.getLogger(Sessions.class);

    private final JdbcClient sql;
    private final Clock clock;
    private final SecureRandom random = new SecureRandom();

    Sessions(JdbcClient sql, Clock clock) {
        this.sql = sql;
        this.clock = clock;
    }

    record Renewed(long accountId, String refreshToken) {}

    private record Token(UUID session, String secret) {
        static Token parse(String text) {
            int dot = text.indexOf('.');
            if (dot < 0) throw new SessionEndedException();
            try {
                return new Token(UUID.fromString(text.substring(0, dot)), text.substring(dot + 1));
            } catch (IllegalArgumentException notAnId) {
                throw new SessionEndedException();
            }
        }

        @Override
        public String toString() {
            return session + "." + secret;
        }
    }

    /** Starts a session and returns its first refresh token. */
    String open(long accountId) {
        sql.sql("DELETE FROM sessions WHERE expires_at <= ?").param(clock.instant()).update();
        Token token = new Token(UUID.randomUUID(), newSecret());
        sql.sql("INSERT INTO sessions (id, account_id, token_hash, expires_at) VALUES (?, ?, ?, ?)")
                .params(token.session(), accountId, hash(token.secret()), clock.instant().plus(LIFETIME))
                .update();
        return token.toString();
    }

    /**
     * Swaps a refresh token for the next one. The swap is a single UPDATE that names the old hash,
     * so only one of two requests with the same token can win. There is no transaction around this,
     * because the exception at the end would then undo the closing of the session.
     */
    Renewed renew(String refreshToken) {
        Token old = Token.parse(refreshToken);
        long accountId = sql.sql("SELECT account_id FROM sessions WHERE id = ?").param(old.session())
                .query(Long.class).optional().orElseThrow(SessionEndedException::new);

        Token next = new Token(old.session(), newSecret());
        int swapped = sql.sql("UPDATE sessions SET token_hash = ? WHERE id = ? AND token_hash = ? AND expires_at > ?")
                .params(hash(next.secret()), old.session(), hash(old.secret()), clock.instant())
                .update();
        if (swapped == 0) {
            // Either it expired, or two people hold this token and one of them stole it.
            close(refreshToken);
            log.warn("An old refresh token of account {} was used, so its session was closed", accountId);
            throw new SessionEndedException();
        }
        return new Renewed(accountId, next.toString());
    }

    void close(String refreshToken) {
        sql.sql("DELETE FROM sessions WHERE id = ?").param(Token.parse(refreshToken).session()).update();
    }

    void closeAll(long accountId) {
        sql.sql("DELETE FROM sessions WHERE account_id = ?").param(accountId).update();
    }

    private String newSecret() {
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    /** A fast hash is enough here. Unlike a password, a 256-bit random secret cannot be guessed. */
    private static String hash(String secret) {
        try {
            MessageDigest sha = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(sha.digest(secret.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e); // every Java has SHA-256
        }
    }
}
