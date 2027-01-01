package com.manoj.login.auth;

import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Logging in, staying logged in and logging out. */
@Service
public class LoginService {
    private final AuthenticationManager authentication;
    private final LoginThrottle throttle;
    private final Accounts accounts;
    private final Sessions sessions;
    private final AccessTokens accessTokens;
    private final Passwords passwords;

    LoginService(AuthenticationManager authentication, LoginThrottle throttle, Accounts accounts,
                 Sessions sessions, AccessTokens accessTokens, Passwords passwords) {
        this.authentication = authentication;
        this.throttle = throttle;
        this.accounts = accounts;
        this.sessions = sessions;
        this.accessTokens = accessTokens;
        this.passwords = passwords;
    }

    /** The access token goes with each request. The refresh token gets the next pair when it runs out. */
    public record Tokens(String accessToken, long expiresInSeconds, String refreshToken) {}

    public Tokens login(String email, String password) {
        Account account = check(email, password);
        return tokens(account, sessions.open(account.id()));
    }

    /** Reads the account again, so a new role or a switched off account counts from here on. */
    public Tokens refresh(String refreshToken) {
        Sessions.Renewed renewed = sessions.renew(refreshToken);
        return tokens(account(renewed.accountId()), renewed.refreshToken());
    }

    public void logout(String refreshToken) {
        sessions.close(refreshToken);
    }

    public Account account(long id) {
        return accounts.findActive(id).orElseThrow(SessionEndedException::new);
    }

    /** Ends every session, because the old password may have been known to somebody else. */
    @Transactional
    public void changePassword(long id, String current, String next) {
        check(account(id).email(), current);
        accounts.setPassword(id, passwords.hash(next));
        sessions.closeAll(id);
    }

    private Account check(String email, String password) {
        throttle.start(email);
        Object account = authentication
                .authenticate(UsernamePasswordAuthenticationToken.unauthenticated(email, password))
                .getPrincipal();
        throttle.succeeded(email);
        return (Account) account;
    }

    private Tokens tokens(Account account, String refreshToken) {
        return new Tokens(accessTokens.create(account), AccessTokens.LIFETIME.toSeconds(), refreshToken);
    }
}
