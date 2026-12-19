package io.mikaple.crythst.creative.auth;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PasswordHashTest {
    @Test
    void hashesAndVerifiesPasswordsWithSalt() {
        final String salt = PasswordHash.newSalt();
        final String hash = PasswordHash.hash("secret123", salt);
        assertTrue(PasswordHash.verify("secret123", salt, hash));
        assertFalse(PasswordHash.verify("wrong", salt, hash));
        assertNotEquals(hash, PasswordHash.hash("secret123", PasswordHash.newSalt()));
    }
}
