package com.manoj.login.web;

import com.manoj.login.auth.LoginService;
import com.manoj.login.auth.LoginService.Tokens;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** What everybody can do: log in and out, and look after their own account. */
@RestController
@RequestMapping("/api")
class LoginApi {
    private final LoginService logins;

    LoginApi(LoginService logins) {
        this.logins = logins;
    }

    record LoginForm(@NotBlank @Size(max = 120) String email, @NotBlank @Size(max = 200) String password) {}

    record RefreshForm(@NotBlank @Size(max = 200) String refreshToken) {}

    record PasswordForm(@NotBlank @Size(max = 200) String current, @NotBlank @Size(max = 200) String next) {}

    @PostMapping("/login")
    Tokens login(@Valid @RequestBody LoginForm form) {
        return logins.login(AccountForm.cleanEmail(form.email()), form.password());
    }

    @PostMapping("/refresh")
    Tokens refresh(@Valid @RequestBody RefreshForm form) {
        return logins.refresh(form.refreshToken());
    }

    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void logout(@Valid @RequestBody RefreshForm form) {
        logins.logout(form.refreshToken());
    }

    /** The id comes from the checked token, never from the request, so nobody can ask for someone else. */
    @GetMapping("/me")
    AccountView me(@AuthenticationPrincipal Jwt token) {
        return AccountView.of(logins.account(Long.parseLong(token.getSubject())));
    }

    @PutMapping("/me/password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void changePassword(@AuthenticationPrincipal Jwt token, @Valid @RequestBody PasswordForm form) {
        logins.changePassword(Long.parseLong(token.getSubject()), form.current(), form.next());
    }
}
