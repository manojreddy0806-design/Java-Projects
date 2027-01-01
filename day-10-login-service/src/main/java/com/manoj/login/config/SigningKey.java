package com.manoj.login.config;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.ParseException;

/** The key pair that signs tokens. It is made once and kept in a file, so tokens survive a restart. */
final class SigningKey {
    private SigningKey() {}

    static RSAKey load(Path file) throws IOException, ParseException, JOSEException {
        if (Files.exists(file)) return RSAKey.parse(Files.readString(file));

        RSAKey key = new RSAKeyGenerator(2048).keyIDFromThumbprint(true).generate();
        Path folder = Files.createDirectories(file.toAbsolutePath().getParent());
        // Java lets only the owner read a temporary file, and moving it keeps that.
        Path temporary = Files.createTempFile(folder, "key", ".tmp");
        Files.writeString(temporary, key.toJSONString());
        Files.move(temporary, file);
        return key;
    }
}
