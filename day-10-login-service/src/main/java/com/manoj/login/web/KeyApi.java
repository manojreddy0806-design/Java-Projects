package com.manoj.login.web;

import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** Publishes the public half of the key, so other services can check tokens but cannot make them. */
@RestController
class KeyApi {
    private final Map<String, Object> publicKeys;

    KeyApi(RSAKey key) {
        this.publicKeys = new JWKSet(key.toPublicJWK()).toJSONObject();
    }

    @GetMapping("/.well-known/jwks.json")
    Map<String, Object> keys() {
        return publicKeys;
    }
}
