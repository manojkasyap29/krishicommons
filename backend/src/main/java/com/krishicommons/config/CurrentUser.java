package com.krishicommons.config;

/**
 * Per-request holder for the authenticated profile id. The API is stateless — identity
 * arrives in the bearer token on every call and is cleared when the request ends.
 */
public final class CurrentUser {

    private static final ThreadLocal<String> PROFILE_ID = new ThreadLocal<>();

    private CurrentUser() {
    }

    public static void set(String profileId) {
        PROFILE_ID.set(profileId);
    }

    public static String get() {
        return PROFILE_ID.get();
    }

    public static boolean isPresent() {
        return PROFILE_ID.get() != null;
    }

    public static void clear() {
        PROFILE_ID.remove();
    }
}
