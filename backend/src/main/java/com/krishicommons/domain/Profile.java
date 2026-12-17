package com.krishicommons.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

/**
 * A contributor. Pseudonyms are allowed, but the handle and contribution history are
 * persistent — reputation comes from documented contribution, never from follower counts.
 *
 * Privacy: phone is stored but never leaves the server in any DTO, and location is held
 * at district level only. There is no exact-GPS column by design.
 */
@Entity
@Table(name = "profiles")
public class Profile {

    @Id
    public String id = UUID.randomUUID().toString();

    @Column(unique = true, nullable = false)
    public String handle;

    public String displayName;

    /** Never exposed through the API. */
    public String phone;

    public String role = "other";

    public String state;

    public String district;

    public String primaryLanguage = "en";

    public String verificationLevel = "phone_verified";

    public int reputation = 0;

    @Column(length = 600)
    public String bio;

    public String expertise;

    public String organisation;

    public Instant createdAt = Instant.now();

    public Profile() {
    }

    public Profile(String handle, String displayName, String role, String state, String district) {
        this.handle = handle;
        this.displayName = displayName;
        this.role = role;
        this.state = state;
        this.district = district;
    }
}
