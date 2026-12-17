package com.krishicommons.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.Table;

import java.time.Instant;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * The oral knowledge archive.
 *
 * The deepest agricultural knowledge in India belongs to people who will never type a post:
 * elders who have read a particular sky over a particular field for fifty years. That
 * knowledge is not being lost because it is wrong — it is being lost because nobody wrote it
 * down before the person who held it died. A recording plus a transcript is the lowest-effort
 * way to capture it, and often the only one that will actually happen.
 *
 * Two deliberate decisions in this model:
 *
 * 1. The speaker is not the contributor. In practice a grandchild records their grandfather,
 *    or a student records a fisher. The speaker is credited as the source of the knowledge;
 *    the contributor is credited only for the work of recording it.
 *
 * 2. Consent is a stored field, not an assumption. Recording someone and publishing them is
 *    something done to a person, and the record states who confirmed they agreed and what
 *    they were told. A record cannot be published without it.
 */
@Entity
@Table(name = "oral_records")
public class OralRecord {

    @Id
    public String id = UUID.randomUUID().toString();

    @Column(nullable = false, length = 240)
    public String title;

    /** One paragraph in the platform's working language, so the archive is browsable. */
    @Column(length = 1200)
    public String summary;

    // ---------- the speaker: whose knowledge this is ----------

    @Column(nullable = false)
    public String speakerName;

    /** farmer, fisher, shepherd, potter-turned-grower — in their own words. */
    public String speakerRole;

    /**
     * What gives this person standing to say it: "has farmed the same two acres in Vemagal
     * since 1968". Not a credential — a reason to listen.
     */
    @Column(length = 600)
    public String speakerContext;

    public String state;

    public String district;

    // ---------- the recording ----------

    /** Media asset id for the audio. */
    public String audioMediaId;

    public int durationSeconds;

    /** The language actually spoken. */
    public String language = "kn";

    @Column(length = 30000)
    public String transcript;

    /** Optional translation of the transcript, usually into English. */
    public String translationLanguage;

    @Column(length = 30000)
    public String translation;

    public LocalDate recordedOn;

    public String recordedByHandle;

    // ---------- consent ----------

    public boolean consentConfirmed = false;

    /** What the speaker was told, recorded by the person who asked them. */
    @Column(length = 800)
    public String consentNote;

    // ---------- curation ----------

    /** draft | published | archived */
    public String status = "draft";

    public int listenCount = 0;

    /** Set when this account has been distilled into a knowledge card. */
    public String knowledgeCardId;

    @ManyToMany(fetch = FetchType.EAGER)
    @JoinTable(name = "oral_record_tags",
            joinColumns = @JoinColumn(name = "record_id"),
            inverseJoinColumns = @JoinColumn(name = "tag_id"))
    public Set<Tag> tags = new HashSet<>();

    public Instant createdAt = Instant.now();

    public Instant updatedAt = Instant.now();

    public OralRecord() {
    }
}
