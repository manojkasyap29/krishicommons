package com.krishicommons.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * A boot-time guard against the three ways this build could be deployed unsafely.
 *
 * Each of these is a real mistake that is easy to make and invisible once made: shipping
 * with the demo login enabled, signing tokens with the committed development secret, or
 * leaving the knowledge layer open to self-assigned moderator roles. Rather than trusting
 * a deployment checklist, the application refuses to start.
 *
 * The check only bites once dummy authentication is off — that is the signal that this is
 * no longer a demo. Running locally is unaffected.
 */
@Component
public class StartupSecurityCheck {

    static final String DEV_SECRET_MARKER = "dev-only-insecure-secret-change-me";

    private final boolean dummyMode;
    private final String authSecret;
    private final boolean allowRoleSelfAssignment;
    private final boolean h2ConsoleEnabled;

    public StartupSecurityCheck(
            @Value("${krishi.auth.dummy-mode:true}") boolean dummyMode,
            @Value("${krishi.auth.secret}") String authSecret,
            @Value("${krishi.auth.allow-role-self-assignment:true}") boolean allowRoleSelfAssignment,
            @Value("${spring.h2.console.enabled:false}") boolean h2ConsoleEnabled) {
        this.dummyMode = dummyMode;
        this.authSecret = authSecret;
        this.allowRoleSelfAssignment = allowRoleSelfAssignment;
        this.h2ConsoleEnabled = h2ConsoleEnabled;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void verify() {
        List<String> problems = problems();
        if (!problems.isEmpty()) {
            throw new IllegalStateException(
                    "Refusing to start — unsafe configuration:\n  - "
                            + String.join("\n  - ", problems));
        }
    }

    /** Package-private so a test can assert the rules without booting a context. */
    List<String> problems() {
        List<String> problems = new ArrayList<>();
        if (dummyMode) {
            // Demo mode. Everything below is expected, and saying so keeps the warning
            // meaningful rather than something developers learn to ignore.
            return problems;
        }
        if (authSecret == null || authSecret.isBlank() || DEV_SECRET_MARKER.equals(authSecret)) {
            problems.add("krishi.auth.secret is still the development value. "
                    + "Set KRISHI_AUTH_SECRET to a random 32+ byte secret.");
        } else if (authSecret.length() < 32) {
            problems.add("krishi.auth.secret is shorter than 32 characters.");
        }
        if (allowRoleSelfAssignment) {
            problems.add("krishi.auth.allow-role-self-assignment is true outside demo mode, "
                    + "which lets any caller claim a moderator role at sign-up. "
                    + "Set KRISHI_ALLOW_ROLE_SELF_ASSIGNMENT=false.");
        }
        if (h2ConsoleEnabled) {
            problems.add("The H2 console is enabled outside demo mode. "
                    + "Set spring.h2.console.enabled=false.");
        }
        return problems;
    }
}
