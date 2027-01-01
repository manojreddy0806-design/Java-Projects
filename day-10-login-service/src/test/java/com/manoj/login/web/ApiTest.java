package com.manoj.login.web;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.manoj.login.TestAccounts;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** Sends requests through the security filters and the whole app, with real tokens. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestAccounts.class)
abstract class ApiTest {
    static final String MANAGER = "mia@example.com";
    static final String STAFF = "ana@example.com";

    @Autowired
    MockMvc mvc;
    @Autowired
    TestAccounts accounts;
    @Autowired
    ObjectMapper json;

    @BeforeEach
    void setUp() {
        accounts.reset();
    }

    ResultActions tryLogin(String email, String password) throws Exception {
        return send("/api/login", "{\"email\":\"%s\",\"password\":\"%s\"}".formatted(email, password));
    }

    /** Logs in and returns both tokens. */
    JsonNode login(String email) throws Exception {
        return body(tryLogin(email, TestAccounts.PASSWORD).andExpect(status().isOk()));
    }

    String accessToken(String email) throws Exception {
        return login(email).get("accessToken").asText();
    }

    ResultActions refresh(String refreshToken) throws Exception {
        return send("/api/refresh", "{\"refreshToken\":\"" + refreshToken + "\"}");
    }

    ResultActions send(String address, String body) throws Exception {
        return mvc.perform(post(address).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    ResultActions call(HttpMethod method, String address, String accessToken, String body) throws Exception {
        return mvc.perform(request(method, address).header("Authorization", "Bearer " + accessToken)
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    ResultActions me(String accessToken) throws Exception {
        return call(HttpMethod.GET, "/api/me", accessToken, "");
    }

    JsonNode body(ResultActions result) throws Exception {
        return json.readTree(result.andReturn().getResponse().getContentAsString());
    }
}
