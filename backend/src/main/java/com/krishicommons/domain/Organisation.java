package com.krishicommons.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

/**
 * An FPO, co-operative, KVK, university, NGO or company.
 *
 * Organisations matter here for one reason: they are how an individual contributor becomes
 * verifiable. A farmer vouched for by a 240-member producer organisation carries a
 * different weight than an anonymous account, without anyone having to upload documents.
 */
@Entity
@Table(name = "organisations")
public class Organisation {

    @Id
    public String id = UUID.randomUUID().toString();

    @Column(unique = true, nullable = false)
    public String slug;

    @Column(nullable = false)
    public String name;

    /** fpo | cooperative | kvk | university | ngo | startup | department */
    public String type = "fpo";

    @Column(length = 1200)
    public String description;

    public String state;

    public String district;

    public String imageUrl;

    public String website;

    /** What this organisation is willing to vouch for, in its own words. */
    @Column(length = 600)
    public String verificationNote;

    public boolean verified = false;

    public int memberCount = 0;

    public Instant createdAt = Instant.now();

    public Organisation() {
    }

    public Organisation(String slug, String name, String type, String description,
                        String state, String district, String imageUrl) {
        this.slug = slug;
        this.name = name;
        this.type = type;
        this.description = description;
        this.state = state;
        this.district = district;
        this.imageUrl = imageUrl;
    }
}
