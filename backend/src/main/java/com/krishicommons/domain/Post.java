package com.krishicommons.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Id;

import java.time.Instant;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * A structured contribution. There is no generic "post something" type: every post
 * declares what kind of knowledge it carries, and which evidence level backs it.
 */
@Entity
@Table(name = "posts")
public class Post {

    @Id
    public String id = UUID.randomUUID().toString();

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "author_id")
    public Profile author;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "community_id")
    public Community community;

    /** question | field_note | how_to | experiment | local_practice | opportunity | research_summary | alert */
    @Column(nullable = false)
    public String type = Vocab.QUESTION;

    @Column(nullable = false, length = 240)
    public String title;

    @Column(length = 20000)
    public String body;

    public String language = "en";

    public String evidenceLevel = Vocab.FIELD_EXPERIENCE;

    public String status = "published";

    /** Local context promoted to columns so filtering stays cheap. */
    public String season;

    public LocalDate observedOn;

    public String imageUrl;

    /**
     * image | video, or null for older rows. Posts are rendered media-forward in the feed,
     * and a video needs a <video> element with a poster rather than an <img>.
     */
    public String mediaKind;

    /** Poster frame for a video, produced by the media worker. */
    public String mediaPosterUrl;

    /**
     * The stored image's pixel dimensions, so the feed can reserve the right shape
     * before the file arrives and nothing shifts as it loads. Null when unknown.
     */
    public Integer imageWidth;

    public Integer imageHeight;

    /** The 480px version, used as a placeholder while the full image downloads. */
    @Column(length = 500)
    public String thumbUrl;

    public int upvotes = 0;

    public int commentCount = 0;

    public int viewCount = 0;

    /** Set when a moderator has turned this thread into a knowledge card. */
    public String knowledgeCardId;

    @ManyToMany(fetch = FetchType.EAGER)
    @JoinTable(name = "post_tags",
            joinColumns = @JoinColumn(name = "post_id"),
            inverseJoinColumns = @JoinColumn(name = "tag_id"))
    public Set<Tag> tags = new HashSet<>();

    public Instant createdAt = Instant.now();

    public Instant updatedAt = Instant.now();

    public Post() {
    }
}
