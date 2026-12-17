package com.krishicommons.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.util.UUID;

/**
 * Where a card's claims come from — an internal thread, or an external paper or official
 * recommendation. A published card without sources is not allowed by the product rules.
 */
@Entity
@Table(name = "knowledge_card_sources")
public class KnowledgeCardSource {

    @Id
    public String id = UUID.randomUUID().toString();

    public String cardId;

    /** internal_post | oral_record | external_url | document */
    public String sourceType = "internal_post";

    public String postId;

    /** Set when the source is a recorded account from the oral archive. */
    public String oralRecordId;

    @Column(length = 600)
    public String externalUrl;

    @Column(length = 600)
    public String citation;

    public KnowledgeCardSource() {
    }

    public KnowledgeCardSource(String cardId, String sourceType, String postId,
                               String externalUrl, String citation) {
        this.cardId = cardId;
        this.sourceType = sourceType;
        this.postId = postId;
        this.externalUrl = externalUrl;
        this.citation = citation;
    }

    public static KnowledgeCardSource fromOralRecord(String cardId, String recordId,
                                                     String citation) {
        KnowledgeCardSource source = new KnowledgeCardSource();
        source.cardId = cardId;
        source.sourceType = "oral_record";
        source.oralRecordId = recordId;
        source.citation = citation;
        return source;
    }
}
