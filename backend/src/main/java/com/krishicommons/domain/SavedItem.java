package com.krishicommons.domain;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "saved_items",
        uniqueConstraints = @UniqueConstraint(columnNames = {"profileId", "targetType", "targetId"}))
public class SavedItem {

    @Id
    public String id = UUID.randomUUID().toString();

    public String profileId;

    /** post | knowledge_card */
    public String targetType;

    public String targetId;

    public Instant createdAt = Instant.now();

    public SavedItem() {
    }

    public SavedItem(String profileId, String targetType, String targetId) {
        this.profileId = profileId;
        this.targetType = targetType;
        this.targetId = targetId;
    }
}
