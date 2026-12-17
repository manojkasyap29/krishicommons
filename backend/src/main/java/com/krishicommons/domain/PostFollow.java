package com.krishicommons.domain;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.time.Instant;
import java.util.UUID;

/**
 * Following a thread. Authors and anyone who replies are followed in automatically, which
 * is what makes a question worth asking here: you hear about the answer when it arrives,
 * even a season later.
 */
@Entity
@Table(name = "post_follows",
        uniqueConstraints = @UniqueConstraint(columnNames = {"profileId", "postId"}))
public class PostFollow {

    @Id
    public String id = UUID.randomUUID().toString();

    public String profileId;

    public String postId;

    public Instant createdAt = Instant.now();

    public PostFollow() {
    }

    public PostFollow(String profileId, String postId) {
        this.profileId = profileId;
        this.postId = postId;
    }
}
