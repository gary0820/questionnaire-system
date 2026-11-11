package com.guizhou.survey.auth;

import com.guizhou.survey.auth.support.InitialPasswordPolicy;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.*;

class InitialPasswordPolicyTest {
    @Test
    void disabledByDefaultIncludingLegacyPendingFlags() {
        InitialPasswordPolicy policy = new InitialPasswordPolicy();
        assertEquals(0, policy.initialFlag());
        assertFalse(policy.requiresChange(1));
        assertFalse(policy.requiresChange(0));
        assertFalse(policy.requiresChange(null));
    }

    @Test
    void canBeExplicitlyEnabledLater() {
        InitialPasswordPolicy policy = new InitialPasswordPolicy();
        ReflectionTestUtils.setField(policy, "enabled", true);
        assertEquals(1, policy.initialFlag());
        assertTrue(policy.requiresChange(1));
        assertFalse(policy.requiresChange(0));
        assertFalse(policy.requiresChange(null));
    }
}
