package com.manoj.login.web;

import com.manoj.login.auth.AccountService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Only managers get here. SecurityConfig says so for everything under /api/accounts. */
@RestController
@RequestMapping("/api/accounts")
class AccountApi {
    private final AccountService accounts;

    AccountApi(AccountService accounts) {
        this.accounts = accounts;
    }

    record ActiveForm(@NotNull Boolean active) {}

    @GetMapping
    List<AccountView> all() {
        return accounts.all().stream().map(AccountView::of).toList();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    AccountView add(@Valid @RequestBody AccountForm form) {
        return AccountView.of(accounts.add(
                AccountForm.cleanEmail(form.email()), form.name().strip(), form.password(), form.role()));
    }

    @PutMapping("/{id}/active")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void setActive(@PathVariable long id, @Valid @RequestBody ActiveForm form,
                   @AuthenticationPrincipal Jwt manager) {
        accounts.setActive(id, form.active(), Long.parseLong(manager.getSubject()));
    }
}
