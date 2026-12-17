package com.krishicommons.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * The knowledge layer — the reason this is not just a forum.
 *
 * A card is distilled from one or more real discussions, carries its applicability
 * (where, which season, which crop), states the evidence behind it, cites its sources,
 * and keeps every revision. Discussions move fast; cards are meant to outlive them.
 */
@Entity
@Table(name = "knowledge_cards")
public class KnowledgeCard {

    @Id
    public String id = UUID.randomUUID().toString();

    @Column(nullable = false, length = 240)
    public String title;

    @Column(nullable = false, length = 1200)
    public String summary;

    @Column(length = 30000)
    public String body;

    /** draft | under_review | published | archived */
    public String status = "draft";

    public String evidenceLevel = Vocab.COMMUNITY_CONFIRMED;

    /** Applicability, stored as comma-separated district/state lists for the MVP. */
    public String applicableStates;

    public String applicableDistricts;

    @Column(length = 600)
    public String climateNote;

    public String season;

    public String language = "en";

    public String imageUrl;

    /** Knowledge lineage: the field note or question this card grew out of. */
    public String originPostId;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "created_by")
    public Profile createdBy;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "reviewed_by")
    public Profile reviewedBy;

    public Instant lastReviewedAt;

    public int version = 1;

    public int viewCount = 0;

    @ManyToMany(fetch = FetchType.EAGER)
    @JoinTable(name = "knowledge_card_tags",
            joinColumns = @JoinColumn(name = "card_id"),
            inverseJoinColumns = @JoinColumn(name = "tag_id"))
    public Set<Tag> tags = new HashSet<>();

    public Instant createdAt = Instant.now();

    public Instant updatedAt = Instant.now();

    public KnowledgeCard() {
    }
}
