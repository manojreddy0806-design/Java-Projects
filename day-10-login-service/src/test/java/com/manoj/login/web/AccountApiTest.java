package com.manoj.login.web;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.http.HttpMethod.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.manoj.login.TestAccounts;
import org.junit.jupiter.api.Test;

class AccountApiTest extends ApiTest {
    private static final String NEW_ACCOUNT =
            "{\"email\":\"%s\",\"name\":\"Ben Ortiz\",\"password\":\"%s\",\"role\":\"STAFF\"}";

    @Test
    void onlyManagersGetIn() throws Exception {
        mvc.perform(get("/api/accounts")).andExpect(status().isUnauthorized());
        String staff = accessToken(STAFF);
        call(GET, "/api/accounts", staff, "").andExpect(status().isForbidden());
        call(POST, "/api/accounts", staff, NEW_ACCOUNT.formatted("ben@example.com", "a long password"))
                .andExpect(status().isForbidden());
        call(PUT, "/api/accounts/1/active", staff, "{\"active\":false}").andExpect(status().isForbidden());
        call(GET, "/api/accounts", accessToken(MANAGER), "")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));
    }

    @Test
    void addressesThatAreNotListedNeedAToken() throws Exception {
        mvc.perform(get("/api/something-new")).andExpect(status().isUnauthorized());
        call(GET, "/api/something-new", accessToken(STAFF), "").andExpect(status().isNotFound());
    }

    @Test
    void aNewAccountCanLogIn() throws Exception {
        String manager = accessToken(MANAGER);
        call(POST, "/api/accounts", manager, NEW_ACCOUNT.formatted("Ben@Example.com", "a long password"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.email").value("ben@example.com"));
        tryLogin("ben@example.com", "a long password").andExpect(status().isOk());

        call(POST, "/api/accounts", manager, NEW_ACCOUNT.formatted("ben@example.com", "a long password"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("ben@example.com already has an account"));
    }

    @Test
    void refusesWeakPasswordsAndWrongFields() throws Exception {
        String manager = accessToken(MANAGER);
        call(POST, "/api/accounts", manager, NEW_ACCOUNT.formatted("ben@example.com", "short"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("A password needs at least 12 characters"));
        // 40 characters, but 80 bytes.
        call(POST, "/api/accounts", manager, NEW_ACCOUNT.formatted("ben@example.com", "\\u00e9".repeat(40)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("A password can have at most 72 bytes"));
        call(POST, "/api/accounts", manager, "{\"email\":\"nobody\",\"name\":\"\",\"password\":\"a long password\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.length()").value(3));
    }

    @Test
    void switchingAnAccountOffEndsItsSessions() throws Exception {
        var ana = login(STAFF);
        String manager = accessToken(MANAGER);
        call(PUT, "/api/accounts/2/active", manager, "{\"active\":false}").andExpect(status().isNoContent());

        refresh(ana.get("refreshToken").asText()).andExpect(status().isUnauthorized());
        me(ana.get("accessToken").asText()).andExpect(status().isUnauthorized());
        tryLogin(STAFF, TestAccounts.PASSWORD)
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").value("Wrong email or password"));
        assertEquals(1, accounts.sessions(), "only the manager is still logged in");

        call(PUT, "/api/accounts/2/active", manager, "{\"active\":true}").andExpect(status().isNoContent());
        login(STAFF);
    }

    @Test
    void aManagerCannotLockThemselvesOut() throws Exception {
        String manager = accessToken(MANAGER);
        call(PUT, "/api/accounts/1/active", manager, "{\"active\":false}").andExpect(status().isConflict());
        call(PUT, "/api/accounts/99/active", manager, "{\"active\":false}").andExpect(status().isNotFound());
    }
}
