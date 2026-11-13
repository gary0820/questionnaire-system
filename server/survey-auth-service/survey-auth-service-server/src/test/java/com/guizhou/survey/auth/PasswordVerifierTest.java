package com.guizhou.survey.auth;

import com.guizhou.survey.auth.support.PasswordVerifier;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PasswordVerifierTest {

    private final PasswordVerifier verifier = new PasswordVerifier();

    @Test
    void matchesPlaintextExactly() {
        assertTrue(verifier.matches("123456", "123456"));
        assertFalse(verifier.matches("123456", "123457"));
        assertFalse(verifier.matches("", ""));
    }

    @Test
    void legacyBcryptIsOnlyCheckedForMigration() {
        String legacyHash = "$2a$10$njZaz5Yxjp4kz5u5Otxi4OCybIZyAG8uUvEe.1boe5Oa7DHhwO/6W";

        assertTrue(verifier.isLegacyHash(legacyHash));
        assertTrue(verifier.matches("admin123", legacyHash));
        assertFalse(verifier.matches("wrong-password", legacyHash));
    }
}
