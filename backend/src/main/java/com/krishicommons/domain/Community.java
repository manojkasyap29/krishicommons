package com.krishicommons.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

/**
 * A community. Layered and multi-axis: a community is a domain, a geography, a crop or a
 * profession, and may sit under a parent. A post lives in one community but carries tags
 * across every other axis.
 */
@Entity
@Table(name = "communities")
public class Community {

    @Id
    public String id = UUID.randomUUID().toString();

    @Column(unique = true, nullable = false)
    public String slug;

    @Column(nullable = false)
    public String name;

    @Column(length = 800)
    public String description;

    /** domain | geography | crop | profession */
    public String type = "domain";

    public String parentSlug;

    @Column(length = 1200)
    public String rules;

    public String imageUrl;

    public int memberCount = 0;

    public int postCount = 0;

    public Instant createdAt = Instant.now();

    public Community() {
    }

    public Community(String slug, String name, String type, String description, String imageUrl) {
        this.slug = slug;
        this.name = name;
        this.type = type;
        this.description = description;
        this.imageUrl = imageUrl;
    }
}
