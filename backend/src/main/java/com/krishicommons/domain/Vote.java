package com.krishicommons.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.time.Instant;
import java.util.UUID;

/**
 * A "useful" vote. One row per profile per target, so a vote can be withdrawn and never
 * double-counted. Votes raise visibility; they never raise an evidence level.
 */
@Entity
@Table(name = "votes",
        uniqueConstraints = @UniqueConstraint(columnNames = {"profileId", "targetType", "targetId"}))
public class Vote {

    @Id
    public String id = UUID.randomUUID().toString();

    public String profileId;

    /** post | comment */
    public String targetType;

    public String targetId;

    /** Named explicitly: "value" is a reserved word in H2 and several other engines. */
    @Column(name = "vote_value")
    public int value = 1;

    public Instant createdAt = Instant.now();

    public Vote() {
    }

    public Vote(String profileId, String targetType, String targetId) {
        this.profileId = profileId;
        this.targetType = targetType;
        this.targetId = targetId;
    }
}
