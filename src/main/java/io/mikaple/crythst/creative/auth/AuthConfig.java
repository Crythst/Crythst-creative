package io.mikaple.crythst.creative.auth;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Persistent AuthMe-style login settings (without 2FA/TOTP). */
public final class AuthConfig {
    public boolean registrationEnabled = true;
    public boolean allowChat = false;
    public boolean allowMovement = false;
    public List<String> allowedCommands = new ArrayList<>(List.of(
            "login", "log", "l", "register", "reg", "changepassword", "cpd"));
    public int loginTimeoutSeconds = 30;
    public int reminderIntervalSeconds = 5;
    public boolean kickOnWrongPassword = false;
    public int maxRegPerIp = 10;
    public int minPasswordLength = 5;
    public int maxPasswordLength = 30;
    public List<String> unsafePasswords = new ArrayList<>(List.of(
            "123456", "password", "qwerty", "12345", "54321", "123456789", "help"));
    public boolean sessionEnabled = true;
    public int sessionTimeoutMinutes = 10;
    public boolean preventOtherCase = true;
    public boolean protectInventoryBeforeLogin = true;
    public boolean applyBlindEffect = false;
    public boolean useWelcomeMessage = true;
    public String welcomeMessage = "Welcome, {player}!";

    public AuthConfig sanitise() {
        if (allowedCommands == null) {
            allowedCommands = new ArrayList<>();
        }
        allowedCommands = new ArrayList<>(allowedCommands.stream()
                .filter(value -> value != null && !value.isBlank())
                .map(value -> value.trim().replaceFirst("^/+", "")
                        .toLowerCase(Locale.ROOT))
                .distinct().toList());
        if (unsafePasswords == null) {
            unsafePasswords = new ArrayList<>();
        }
        unsafePasswords = new ArrayList<>(unsafePasswords.stream()
                .filter(value -> value != null && !value.isBlank())
                .map(value -> value.trim().toLowerCase(Locale.ROOT))
                .distinct().toList());
        minPasswordLength = Math.clamp(minPasswordLength, 1, 128);
        maxPasswordLength = Math.clamp(maxPasswordLength, minPasswordLength, 256);
        loginTimeoutSeconds = Math.max(0, loginTimeoutSeconds);
        reminderIntervalSeconds = Math.max(0, reminderIntervalSeconds);
        maxRegPerIp = Math.max(0, maxRegPerIp);
        sessionTimeoutMinutes = Math.max(0, sessionTimeoutMinutes);
        if (welcomeMessage == null) {
            welcomeMessage = "";
        }
        return this;
    }
}
