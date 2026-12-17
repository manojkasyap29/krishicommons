package com.krishicommons.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.util.Base64;

/**
 * Minimal HMAC-signed token with the same shape as a JWT (header.payload.signature).
 *
 * This is deliberately hand-rolled rather than pulled from a JWT library: the MVP runs in
 * dummy-auth mode, and keeping the structure visible makes the real swap obvious later.
 */
@Service
public class TokenService {

    private final String secret;
    private final long ttlMinutes;

    public TokenService(@Value("${krishi.auth.secret}") String secret,
                        @Value("${krishi.auth.token-ttl-minutes}") long ttlMinutes) {
        this.secret = secret;
        this.ttlMinutes = ttlMinutes;
    }

    public String issue(String profileId) {
        long exp = System.currentTimeMillis() + ttlMinutes * 60_000L;
        String header = b64("{\"alg\":\"HS256\",\"typ\":\"JWT\"}");
        String payload = b64("{\"sub\":\"" + profileId + "\",\"exp\":" + exp + "}");
        String body = header + "." + payload;
        return body + "." + sign(body);
    }

    /** Returns the profile id, or null when the token is missing, tampered with, or expired. */
    public String verify(String token) {
        if (token == null || token.isBlank()) return null;
        String[] parts = token.split("\\.");
        if (parts.length != 3) return null;

        String body = parts[0] + "." + parts[1];
        if (!sign(body).equals(parts[2])) return null;

        String payload = new String(Base64.getUrlDecoder().decode(parts[1]), StandardCharsets.UTF_8);
        String sub = extract(payload, "sub");
        String exp = extract(payload, "exp");
        if (sub == null || exp == null) return null;

        try {
            if (Long.parseLong(exp) < System.currentTimeMillis()) return null;
        } catch (NumberFormatException e) {
            return null;
        }
        return sub;
    }

    private String sign(String body) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return Base64.getUrlEncoder().withoutPadding()
                    .encodeToString(mac.doFinal(body.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException("Unable to sign token", e);
        }
    }

    private static String b64(String raw) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(raw.getBytes(StandardCharsets.UTF_8));
    }

    private static String extract(String json, String key) {
        int i = json.indexOf("\"" + key + "\"");
        if (i < 0) return null;
        int colon = json.indexOf(':', i);
        if (colon < 0) return null;
        int start = colon + 1;
        while (start < json.length() && (json.charAt(start) == ' ' || json.charAt(start) == '"')) start++;
        int end = start;
        while (end < json.length() && json.charAt(end) != '"' && json.charAt(end) != ','
                && json.charAt(end) != '}') end++;
        return json.substring(start, end).trim();
    }
}
