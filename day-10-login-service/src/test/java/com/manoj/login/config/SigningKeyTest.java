package com.manoj.login.config;

import static org.junit.jupiter.api.Assertions.*;

import com.nimbusds.jose.jwk.RSAKey;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SigningKeyTest {
    @TempDir
    private Path folder;

    @Test
    void isMadeOnceAndThenReadFromItsFile() throws Exception {
        Path file = folder.resolve("data/signing-key.json");
        RSAKey first = SigningKey.load(file);
        assertTrue(first.isPrivate());
        assertEquals(first, SigningKey.load(file));
        try (Stream<Path> files = Files.list(file.getParent())) {
            assertEquals(1, files.count(), "no temporary file should be left");
        }
    }

    @Test
    void onlyItsOwnerCanReadIt() throws Exception {
        Path file = folder.resolve("signing-key.json");
        SigningKey.load(file);
        if (Files.getFileStore(file).supportsFileAttributeView("posix")) { // not on Windows
            assertEquals("rw-------", PosixFilePermissions.toString(Files.getPosixFilePermissions(file)));
        }
    }
}
