package com.manoj.login.web;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.fasterxml.jackson.databind.JsonNode;
import com.manoj.login.TestAccounts;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.test.web.servlet.ResultActions;

class LoginApiTest extends ApiTest {

    @Test
    void logsInAndShowsWhoYouAre() throws Exception {
        JsonNode tokens = body(tryLogin(" Ana@Example.com ", TestAccounts.PASSWORD).andExpect(status().isOk()));
        assertEquals(300, tokens.get("expiresInSeconds").asInt());
        me(tokens.get("accessToken").asText())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(STAFF))
                .andExpect(jsonPath("$.role").value("STAFF"))
                .andExpect(jsonPath("$.passwordHash").doesNotExist());
    }

    @Test
    void wrongPasswordAndUnknownEmailGetTheSameAnswer() throws Exception {
        JsonNode wrongPassword = body(tryLogin(STAFF, "not the password").andExpect(status().isUnauthorized()));
        JsonNode unknownEmail = body(tryLogin("nobody@example.com", "not the password")
                .andExpect(status().isUnauthorized()));
        assertEquals("Wrong email or password", wrongPassword.get("detail").asText());
        assertEquals(wrongPassword, unknownEmail);
    }

    @Test
    void stopsAfterFiveWrongPasswordsEvenForTheRightOne() throws Exception {
        for (int i = 0; i < 5; i++) tryLogin(STAFF, "wrong").andExpect(status().isUnauthorized());
        tryLogin(STAFF, TestAccounts.PASSWORD)
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists("Retry-After"));
        login(MANAGER);
    }

    @Test
    void aRefreshTokenWorksOnce() throws Exception {
        String first = login(STAFF).get("refreshToken").asText();
        JsonNode next = body(refresh(first).andExpect(status().isOk()));
        assertNotEquals(first, next.get("refreshToken").asText());
        me(next.get("accessToken").asText()).andExpect(status().isOk());
        refresh(next.get("refreshToken").asText()).andExpect(status().isOk());
    }

    @Test
    void usingAnOldRefreshTokenEndsThatSessionOnly() throws Exception {
        String stolen = login(STAFF).get("refreshToken").asText();
        String otherPhone = login(STAFF).get("refreshToken").asText();
        String newest = body(refresh(stolen)).get("refreshToken").asText();

        refresh(stolen).andExpect(status().isUnauthorized());
        refresh(newest).andExpect(status().isUnauthorized());
        refresh(otherPhone).andExpect(status().isOk());
    }

    @Test
    void refusesRefreshTokensThatWereNeverGivenOut() throws Exception {
        refresh("rubbish").andExpect(status().isUnauthorized());
        refresh("rubbish.rubbish").andExpect(status().isUnauthorized());
        refresh("7d444840-9dc0-11d1-b245-5ffdce74fad2.secret").andExpect(status().isUnauthorized());
        refresh("").andExpect(status().isBadRequest());
    }

    @Test
    void loggingOutEndsTheSession() throws Exception {
        String token = login(STAFF).get("refreshToken").asText();
        send("/api/logout", "{\"refreshToken\":\"" + token + "\"}").andExpect(status().isNoContent());
        refresh(token).andExpect(status().isUnauthorized());
        assertEquals(0, accounts.sessions());
    }

    @Test
    void aNewPasswordEndsEverySession() throws Exception {
        String otherPhone = login(STAFF).get("refreshToken").asText();
        String access = accessToken(STAFF);

        changePassword(access, "not the password", "a brand new password").andExpect(status().isUnauthorized());
        changePassword(access, TestAccounts.PASSWORD, "short").andExpect(status().isBadRequest());
        refresh(otherPhone).andExpect(status().isOk());

        changePassword(access, TestAccounts.PASSWORD, "a brand new password").andExpect(status().isNoContent());
        assertEquals(0, accounts.sessions());
        tryLogin(STAFF, TestAccounts.PASSWORD).andExpect(status().isUnauthorized());
        tryLogin(STAFF, "a brand new password").andExpect(status().isOk());
    }

    private ResultActions changePassword(
            String accessToken, String current, String next) throws Exception {
        return call(HttpMethod.PUT, "/api/me/password", accessToken,
                "{\"current\":\"%s\",\"next\":\"%s\"}".formatted(current, next));
    }
}
