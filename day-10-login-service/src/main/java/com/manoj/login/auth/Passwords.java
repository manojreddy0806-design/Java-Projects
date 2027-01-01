package com.manoj.login.auth;

import java.nio.charset.StandardCharsets;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/** The rules for a new password. Only its hash is kept. */
@Component
class Passwords {
    private static final int SHORTEST = 12;
    private static final int MOST_BYTES = 72; // bcrypt cannot use more than this

    private final PasswordEncoder encoder;

    Passwords(PasswordEncoder encoder) {
        this.encoder = encoder;
    }

    String hash(String password) {
        if (password.length() < SHORTEST) {
            throw new WeakPasswordException("A password needs at least " + SHORTEST + " characters");
        }
        if (password.getBytes(StandardCharsets.UTF_8).length > MOST_BYTES) {
            throw new WeakPasswordException("A password can have at most " + MOST_BYTES + " bytes");
        }
        return encoder.encode(password);
    }
}
