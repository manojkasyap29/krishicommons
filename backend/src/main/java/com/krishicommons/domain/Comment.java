package com.krishicommons.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "comments")
public class Comment {

    @Id
    public String id = UUID.randomUUID().toString();

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "post_id")
    public Post post;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "author_id")
    public Profile author;

    /** Null for a top-level comment; nesting is one parent deep per level. */
    public String parentCommentId;

    @Column(nullable = false, length = 8000)
    public String body;

    public String status = "published";

    public int upvotes = 0;

    /**
     * A structured reaction rather than a bare upvote: tried_this | worked_here |
     * needs_verification. Null for an ordinary reply.
     */
    public String signal;

    public Instant createdAt = Instant.now();

    public Comment() {
    }
}
