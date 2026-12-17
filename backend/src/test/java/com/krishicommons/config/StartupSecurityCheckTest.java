package com.krishicommons.config;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The deployment guard, checked without booting a context. The point of these is that the
 * failure mode they prevent — shipping the demo configuration — produces no error at all
 * on its own, so only a test proves the guard still works.
 */
class StartupSecurityCheckTest {

    private static StartupSecurityCheck check(boolean dummy, String secret,
                                              boolean selfAssign, boolean h2) {
        return new StartupSecurityCheck(dummy, secret, selfAssign, h2);
    }

    @Test
    @DisplayName("Demo mode is allowed to be insecure, and says nothing")
    void demoModePasses() {
        assertThat(check(true, StartupSecurityCheck.DEV_SECRET_MARKER, true, true).problems())
                .isEmpty();
    }

    @Test
    @DisplayName("Real mode refuses the committed development secret")
    void realModeRejectsDevSecret() {
        assertThat(check(false, StartupSecurityCheck.DEV_SECRET_MARKER, false, false).problems())
                .anyMatch(p -> p.contains("krishi.auth.secret"));
    }

    @Test
    @DisplayName("Real mode refuses a short secret")
    void realModeRejectsShortSecret() {
        assertThat(check(false, "too-short", false, false).problems())
                .anyMatch(p -> p.contains("shorter than 32"));
    }

    @Test
    @DisplayName("Real mode refuses self-assigned moderator roles and an open H2 console")
    void realModeRejectsSelfAssignmentAndConsole() {
        var problems = check(false, "a".repeat(48), true, true).problems();
        assertThat(problems).anyMatch(p -> p.contains("allow-role-self-assignment"));
        assertThat(problems).anyMatch(p -> p.contains("H2 console"));
    }

    @Test
    @DisplayName("A correctly configured deployment passes")
    void properConfigurationPasses() {
        assertThat(check(false, "a".repeat(48), false, false).problems()).isEmpty();
    }
}
