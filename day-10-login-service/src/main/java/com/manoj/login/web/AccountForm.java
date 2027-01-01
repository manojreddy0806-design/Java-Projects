package com.manoj.login.web;

import com.manoj.login.auth.Role;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.Locale;

/** The JSON for a new account. */
record AccountForm(
        @NotBlank @Size(max = 120) @Email String email,
        @NotBlank @Size(max = 80) @Pattern(regexp = "\\P{Cntrl}*", message = "must be one line of text")
        String name,
        @NotBlank @Size(max = 200) String password,
        @NotNull Role role) {

    static String cleanEmail(String email) {
        return email.strip().toLowerCase(Locale.ROOT);
    }
}
