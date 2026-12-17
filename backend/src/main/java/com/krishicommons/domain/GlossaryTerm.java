package com.krishicommons.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

/**
 * The local terminology dictionary.
 *
 * This is quietly one of the most valuable things the commons can hold. A farmer searching
 * for the pest they know as "kaayi kattu hula" will never find a card that only says
 * "fruit borer". Recording the local name beside the standard one is what makes the rest
 * of the knowledge reachable — and those local names are exactly what is disappearing.
 */
@Entity
@Table(name = "glossary_terms")
public class GlossaryTerm {

    @Id
    public String id = UUID.randomUUID().toString();

    /** The local term, in its own script. */
    @Column(nullable = false)
    public String term;

    /** Roman transliteration, so it can be typed and searched on any keyboard. */
    public String transliteration;

    public String language;

    /** The standard or widely understood name. */
    @Column(nullable = false)
    public String standardName;

    public String scientificName;

    /** crop | pest | disease | tool | practice | fish | livestock | soil | weather */
    public String category = "crop";

    /** Where this word is actually used — a term can be local to one district. */
    public String region;

    @Column(length = 1200)
    public String notes;

    public String contributedByHandle;

    public int useCount = 0;

    public Instant createdAt = Instant.now();

    public GlossaryTerm() {
    }
}
