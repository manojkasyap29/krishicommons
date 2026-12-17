package com.krishicommons.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.time.Instant;
import java.util.UUID;

/**
 * A community-contributed translation of a knowledge card.
 *
 * Translations are first-class records, not a derived view: each carries its translator,
 * its own review state, and its own history of being checked. A card translated badly is
 * worse than one not translated at all, so a translation stays "draft" until a second
 * speaker marks it reviewed.
 */
@Entity
@Table(name = "card_translations",
        uniqueConstraints = @UniqueConstraint(columnNames = {"cardId", "language"}))
public class CardTranslation {

    @Id
    public String id = UUID.randomUUID().toString();

    public String cardId;

    public String language;

    @Column(nullable = false, length = 240)
    public String title;

    @Column(length = 1200)
    public String summary;

    @Column(length = 30000)
    public String body;

    public String translatorHandle;

    public String reviewedByHandle;

    /** draft | published */
    public String status = "draft";

    public Instant createdAt = Instant.now();

    public Instant updatedAt = Instant.now();

    public CardTranslation() {
    }
}
