package com.krishicommons.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

/** Every edit to a card is kept, so a reader can see how the guidance changed and why. */
@Entity
@Table(name = "knowledge_card_revisions")
public class KnowledgeCardRevision {

    @Id
    public String id = UUID.randomUUID().toString();

    public String cardId;

    public int version;

    @Column(length = 240)
    public String title;

    @Column(length = 1200)
    public String summary;

    @Column(length = 30000)
    public String body;

    public String editorHandle;

    @Column(length = 600)
    public String changeNote;

    public Instant createdAt = Instant.now();

    public KnowledgeCardRevision() {
    }

    public KnowledgeCardRevision(String cardId, int version, String title, String summary,
                                 String body, String editorHandle, String changeNote) {
        this.cardId = cardId;
        this.version = version;
        this.title = title;
        this.summary = summary;
        this.body = body;
        this.editorHandle = editorHandle;
        this.changeNote = changeNote;
    }
}
