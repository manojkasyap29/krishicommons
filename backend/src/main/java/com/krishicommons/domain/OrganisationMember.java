package com.krishicommons.domain;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "organisation_members",
        uniqueConstraints = @UniqueConstraint(columnNames = {"organisationId", "profileId"}))
public class OrganisationMember {

    @Id
    public String id = UUID.randomUUID().toString();

    public String organisationId;

    public String profileId;

    /** member | admin */
    public String role = "member";

    /** What this person does within the organisation, for the public page. */
    public String title;

    public Instant joinedAt = Instant.now();

    public OrganisationMember() {
    }

    public OrganisationMember(String organisationId, String profileId, String role, String title) {
        this.organisationId = organisationId;
        this.profileId = profileId;
        this.role = role;
        this.title = title;
    }
}
