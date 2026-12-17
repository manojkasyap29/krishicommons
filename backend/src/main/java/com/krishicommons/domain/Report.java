package com.krishicommons.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

/**
 * Moderation is a first-class part of the MVP, not a later addition: if misinformation,
 * product spam or scams take over, the knowledge commons loses its reason to exist.
 */
@Entity
@Table(name = "reports")
public class Report {

    @Id
    public String id = UUID.randomUUID().toString();

    public String reporterHandle;

    /** post | comment | profile | knowledge_card */
    public String targetType;

    public String targetId;

    @Column(length = 240)
    public String targetLabel;

    /** misinformation | spam_or_promotion | abusive | off_topic | scam | other */
    public String reason;

    @Column(length = 1200)
    public String details;

    /** open | reviewing | actioned | dismissed */
    public String status = "open";

    public String resolvedBy;

    @Column(length = 600)
    public String resolutionNote;

    public Instant resolvedAt;

    public Instant createdAt = Instant.now();

    public Report() {
    }
}
