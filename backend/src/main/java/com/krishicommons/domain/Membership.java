package com.krishicommons.domain;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "community_members",
        uniqueConstraints = @UniqueConstraint(columnNames = {"profileId", "communityId"}))
public class Membership {

    @Id
    public String id = UUID.randomUUID().toString();

    public String profileId;

    public String communityId;

    /** member | moderator | admin */
    public String role = "member";

    public Instant joinedAt = Instant.now();

    public Membership() {
    }

    public Membership(String profileId, String communityId, String role) {
        this.profileId = profileId;
        this.communityId = communityId;
        this.role = role;
    }
}
