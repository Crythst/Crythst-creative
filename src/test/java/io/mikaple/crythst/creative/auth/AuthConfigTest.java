package io.mikaple.crythst.creative.auth;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

class AuthConfigTest {
    @Test
    void sanitiseNormalisesListsAndLengths() {
        final AuthConfig config = new AuthConfig();
        config.allowedCommands = new ArrayList<>(List.of(" /Login ", "login", "", "CHANGEPASSWORD"));
        config.unsafePasswords = new ArrayList<>(List.of(" Password ", "password", ""));
        config.minPasswordLength = 0;
        config.maxPasswordLength = 2;
        config.loginTimeoutSeconds = -5;
        config.reminderIntervalSeconds = -1;
        config.maxRegPerIp = -2;
        config.sessionTimeoutMinutes = -3;
        config.welcomeMessage = null;
        config.sanitise();
        assertEquals(List.of("login", "changepassword"), config.allowedCommands);
        assertEquals(List.of("password"), config.unsafePasswords);
        assertEquals(1, config.minPasswordLength);
        assertEquals(2, config.maxPasswordLength);
        assertEquals(0, config.loginTimeoutSeconds);
        assertEquals(0, config.reminderIntervalSeconds);
        assertEquals(0, config.maxRegPerIp);
        assertEquals(0, config.sessionTimeoutMinutes);
        assertEquals("", config.welcomeMessage);
    }

    @Test
    void passwordPolicyMatchesAuthMeStyleRules() {
        final AuthConfig config = new AuthConfig();
        org.junit.jupiter.api.Assertions.assertFalse(config.kickOnWrongPassword,
                "wrong passwords should report an error without an immediate kick");
        assertNotNull(AuthCommands.validatePassword(null, config));
        assertNotNull(AuthCommands.validatePassword("1234", config));
        assertNotNull(AuthCommands.validatePassword("12345", config));
        assertNotNull(AuthCommands.validatePassword("password", config));
        assertNotNull(AuthCommands.validatePassword("abc def", config));
        assertNull(AuthCommands.validatePassword("R4nd0m!Pass", config));
        config.maxPasswordLength = 8;
        assertNotNull(AuthCommands.validatePassword("R4nd0m!Pass", config));
    }
}
