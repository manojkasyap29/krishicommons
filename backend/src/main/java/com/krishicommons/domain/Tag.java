package com.krishicommons.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.util.UUID;

/**
 * The local-context spine. Every knowledge-bearing post and card is tagged across
 * categories — domain, crop, location, season, method — so that advice which works in
 * Kerala is never silently applied in Rajasthan.
 */
@Entity
@Table(name = "tags")
public class Tag {

    @Id
    public String id = UUID.randomUUID().toString();

    @Column(unique = true, nullable = false)
    public String slug;

    @Column(nullable = false)
    public String name;

    /** domain | crop | livestock | fishery | location | season | method | language | other */
    public String category = "other";

    public int useCount = 0;

    public Tag() {
    }

    public Tag(String slug, String name, String category) {
        this.slug = slug;
        this.name = name;
        this.category = category;
    }
}
