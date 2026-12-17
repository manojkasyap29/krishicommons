package com.krishicommons.service;

import com.krishicommons.common.ApiException;
import com.krishicommons.config.CurrentUser;
import com.krishicommons.config.TokenService;
import com.krishicommons.domain.Profile;
import com.krishicommons.domain.Vocab;
import com.krishicommons.dto.Dtos;
import com.krishicommons.repo.ProfileRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;

/**
 * Dummy authentication for the MVP demo.
 *
 * Any identifier is accepted and any OTP code passes — the point of this build is the
 * knowledge loop, not the login. The shape is deliberately the real one (request a code,
 * verify it, receive a signed token used as a bearer on every later call), so replacing
 * this with a real SMS provider and revocable refresh tokens touches only this class.
 */
@Service
public class AuthService {

    private final ProfileRepository profiles;
    private final TokenService tokens;
    private final boolean dummyMode;
    private final boolean allowRoleSelfAssignment;

    public AuthService(ProfileRepository profiles, TokenService tokens,
                       @Value("${krishi.auth.dummy-mode:true}") boolean dummyMode,
                       @Value("${krishi.auth.allow-role-self-assignment:true}")
                       boolean allowRoleSelfAssignment) {
        this.profiles = profiles;
        this.tokens = tokens;
        this.dummyMode = dummyMode;
        this.allowRoleSelfAssignment = allowRoleSelfAssignment;
    }

    public Dtos.OtpResponse requestOtp(String phone) {
        String message = dummyMode
                ? "Demo mode: any code will work. Enter anything to continue."
                : "A 6-digit code has been sent by SMS.";
        return new Dtos.OtpResponse(true, message, dummyMode ? "000000" : null);
    }

    @Transactional
    public Dtos.AuthResponse verifyOtp(Dtos.OtpVerifyBody body) {
        return signIn(body.phone(), body.displayName(), body.role(), body.state(),
                body.district(), null);
    }

    @Transactional
    public Dtos.AuthResponse login(Dtos.LoginRequest body) {
        return signIn(body.identifier(), body.displayName(), body.role(), body.state(),
                body.district(), body.language());
    }

    /**
     * Finds the profile behind an identifier or creates one. In dummy mode the identifier
     * can be a phone number, a handle, or any text at all.
     */
    private Dtos.AuthResponse signIn(String identifier, String displayName, String role,
                                     String state, String district, String language) {
        String raw = identifier == null ? "" : identifier.trim();
        if (raw.isEmpty()) {
            throw ApiException.badRequest("Enter a phone number or any name to continue.");
        }

        Profile profile = profiles.findByPhone(raw)
                .or(() -> profiles.findByHandle(handleFrom(raw)))
                .orElse(null);

        if (profile == null) {
            profile = new Profile();
            profile.phone = raw;
            profile.handle = uniqueHandle(handleFrom(raw));
            profile.displayName = (displayName == null || displayName.isBlank())
                    ? prettyName(raw) : displayName.trim();
            profile.role = requestedRoleFor(role);
            profile.state = blankToNull(state);
            profile.district = blankToNull(district);
            profile.primaryLanguage = (language == null || language.isBlank()) ? "en" : language;
            profile.verificationLevel = "phone_verified";
            profile.bio = "New contributor on Krishi Commons.";
            profile = profiles.save(profile);
        } else {
            boolean changed = false;
            if (displayName != null && !displayName.isBlank()) {
                profile.displayName = displayName.trim();
                changed = true;
            }
            // Deliberately NOT updating role here. Sign-in must never be able to raise an
            // existing account's privileges: otherwise anyone who knows a handle could sign
            // in as that handle with role=kvk_staff and inherit the knowledge-layer powers.
            // A role change is an account operation, not a side effect of logging in.
            if (state != null && !state.isBlank()) {
                profile.state = state;
                changed = true;
            }
            if (district != null && !district.isBlank()) {
                profile.district = district;
                changed = true;
            }
            if (changed) profile = profiles.save(profile);
        }

        return new Dtos.AuthResponse(tokens.issue(profile.id), Mapper.profile(profile));
    }

    /**
     * The role a new profile may claim at sign-up.
     *
     * In dummy mode the demo personas need to come back as themselves, so a claimed role is
     * honoured. With {@code allow-role-self-assignment: false} — which is what a real
     * deployment runs — a caller cannot hand themselves a moderator role: that has to be
     * granted out of band, by an organisation vouching for them.
     */
    private String requestedRoleFor(String role) {
        if (role == null || role.isBlank()) return "home_grower";
        if (!Vocab.ROLES.contains(role)) return "home_grower";
        if (Vocab.isModeratorRole(role) && !allowRoleSelfAssignment) {
            return "home_grower";
        }
        return role;
    }

    /** True when this profile holds a role trusted with the knowledge layer. */
    public boolean isModerator(Profile profile) {
        return profile != null && Vocab.isModeratorRole(profile.role);
    }

    public boolean currentUserIsModerator() {
        return isModerator(currentProfileOrNull());
    }

    /**
     * The signed-in profile, or a 403 when it is not trusted with the knowledge layer.
     *
     * @param action phrased to complete "Only a verified scientist or KVK staff member can
     *               {action}." — e.g. "publish a knowledge card".
     */
    public Profile requireModerator(String action) {
        Profile profile = requireProfile();
        if (!isModerator(profile)) {
            throw ApiException.forbidden(
                    "Only a verified scientist or KVK staff member can " + action
                            + ". Your contribution is still welcome in the discussion.");
        }
        return profile;
    }

    /** The signed-in profile, or null for an anonymous visitor. */
    public Profile currentProfileOrNull() {
        String id = CurrentUser.get();
        if (id == null) return null;
        return profiles.findById(id).orElse(null);
    }

    /** The signed-in profile, or a 401. */
    public Profile requireProfile() {
        Profile profile = currentProfileOrNull();
        if (profile == null) throw ApiException.unauthorized();
        return profile;
    }

    public String currentProfileId() {
        Profile profile = currentProfileOrNull();
        return profile == null ? null : profile.id;
    }

    private String uniqueHandle(String base) {
        String candidate = base;
        int suffix = 2;
        while (profiles.existsByHandle(candidate)) {
            candidate = base + suffix++;
        }
        return candidate;
    }

    private static String handleFrom(String raw) {
        String slug = raw.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "_")
                .replaceAll("^_+|_+$", "");
        if (slug.isEmpty()) slug = "member";
        if (slug.length() > 24) slug = slug.substring(0, 24);
        return slug;
    }

    private static String prettyName(String raw) {
        if (raw.matches("\\d{6,}")) {
            return "Member " + raw.substring(Math.max(0, raw.length() - 4));
        }
        String cleaned = raw.replaceAll("[_\\-]+", " ").trim();
        return cleaned.substring(0, 1).toUpperCase(Locale.ROOT) + cleaned.substring(1);
    }

    private static String blankToNull(String value) {
        return (value == null || value.isBlank()) ? null : value.trim();
    }
}
