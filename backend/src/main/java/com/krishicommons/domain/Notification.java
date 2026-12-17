package com.krishicommons.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

/**
 * An in-app notification. Deliberately quiet: the commons notifies when someone answered
 * your question, when your work became a knowledge card, or when a moderator decided on
 * something you reported — not to pull you back into a feed.
 */
@Entity
@Table(name = "notifications")
public class Notification {

    @Id
    public String id = UUID.randomUUID().toString();

    public String profileId;

    /** reply | card_created | card_published | report_resolved | translation_added */
    public String kind;

    @Column(nullable = false, length = 240)
    public String title;

    @Column(length = 600)
    public String body;

    /** Client-side route this notification points at. */
    public String link;

    public String actorHandle;

    public boolean read = false;

    public Instant createdAt = Instant.now();

    public Notification() {
    }

    public Notification(String profileId, String kind, String title, String body, String link,
                        String actorHandle) {
        this.profileId = profileId;
        this.kind = kind;
        this.title = title;
        this.body = body;
        this.link = link;
        this.actorHandle = actorHandle;
    }
}
