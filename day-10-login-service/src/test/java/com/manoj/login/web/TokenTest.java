package com.manoj.login.web;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.node.ObjectNode;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.JWSSigner;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.PlainJWT;
import com.nimbusds.jwt.SignedJWT;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;

/** Sends tokens that an attacker could make, and checks that none of them work. */
class TokenTest extends ApiTest {
    @Autowired
    private RSAKey key;

    @Test
    void acceptsATokenMadeTheRightWay() throws Exception {
        // Without this, the tests below could pass for the wrong reason.
        me(signed(claims().build(), JWSAlgorithm.RS256, new RSASSASigner(key))).andExpect(status().isOk());
    }

    @Test
    void refusesATokenThatWasChanged() throws Exception {
        String[] parts = accessToken(STAFF).split("\\.");
        ObjectNode payload = (ObjectNode) json.readTree(Base64.getUrlDecoder().decode(parts[1]));
        assertEquals("STAFF", payload.get("role").asText());
        payload.put("role", "MANAGER");
        String changed = Base64.getUrlEncoder().withoutPadding().encodeToString(json.writeValueAsBytes(payload));
        refused(parts[0] + "." + changed + "." + parts[2]);
    }

    @Test
    void refusesATokenWithoutASignature() throws Exception {
        refused(new PlainJWT(claims().build()).serialize());
    }

    @Test
    void refusesATokenSignedWithAnotherKey() throws Exception {
        RSAKey another = new RSAKeyGenerator(2048).generate();
        refused(signed(claims().build(), JWSAlgorithm.RS256, new RSASSASigner(another)));
    }

    /** The public key is no secret, so it must never work as the password of an HMAC signature. */
    @Test
    void refusesATokenSignedWithThePublicKeyAsAPassword() throws Exception {
        byte[] publicKey = key.toPublicJWK().toJSONString().getBytes(StandardCharsets.UTF_8);
        refused(signed(claims().build(), JWSAlgorithm.HS256, new MACSigner(publicKey)));
        refused(signed(claims().build(), JWSAlgorithm.HS256, new MACSigner(key.toRSAPublicKey().getEncoded())));
    }

    @Test
    void refusesATokenThatRanOutOrIsForSomebodyElse() throws Exception {
        JWSSigner signer = new RSASSASigner(key);
        Instant now = Instant.now();
        refused(signed(claims().expirationTime(Date.from(now.minusSeconds(2))).build(), JWSAlgorithm.RS256, signer));
        refused(signed(claims().issuer("another-service").build(), JWSAlgorithm.RS256, signer));
        refused(signed(claims().audience("another-shop").build(), JWSAlgorithm.RS256, signer));
    }

    /** What the orders API, for example, would do with the published key. */
    @Test
    void anotherServiceCanCheckATokenWithThePublishedKey() throws Exception {
        String published = mvc.perform(get("/.well-known/jwks.json")).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        RSAKey publicKey = JWKSet.parse(published).getKeys().get(0).toRSAKey();
        assertFalse(publicKey.isPrivate(), "the private half must stay here");

        Jwt token = NimbusJwtDecoder.withPublicKey(publicKey.toRSAPublicKey()).build().decode(accessToken(MANAGER));
        assertEquals("1", token.getSubject());
        assertEquals("MANAGER", token.getClaimAsString("role"));
        assertEquals(publicKey.getKeyID(), token.getHeaders().get("kid"));
    }

    private static JWTClaimsSet.Builder claims() {
        Instant now = Instant.now();
        return new JWTClaimsSet.Builder().issuer("login-service").audience("phone-store").subject("1")
                .claim("role", "MANAGER").issueTime(Date.from(now.minusSeconds(60)))
                .expirationTime(Date.from(now.plusSeconds(60)));
    }

    private static String signed(JWTClaimsSet claims, JWSAlgorithm algorithm, JWSSigner signer) throws Exception {
        SignedJWT token = new SignedJWT(new JWSHeader(algorithm), claims);
        token.sign(signer);
        return token.serialize();
    }

    private void refused(String token) throws Exception {
        me(token).andExpect(status().isUnauthorized());
    }
}
