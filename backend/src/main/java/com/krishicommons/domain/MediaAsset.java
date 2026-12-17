package com.krishicommons.domain;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

/**
 * Media metadata. The bytes live on the storage port (local disk here, S3/MinIO later);
 * the database only ever holds keys and dimensions.
 *
 * {@code status} starts as "processing" and the async media worker flips it to "ready"
 * once derivatives exist — which is why an upload never blocks a request thread.
 */
@Entity
@Table(name = "media_assets")
public class MediaAsset {

    @Id
    public String id = UUID.randomUUID().toString();

    public String ownerId;

    public String originalFilename;

    public String contentType;

    /** image | video */
    public String kind = "image";

    /** processing | ready | failed */
    public String status = "processing";

    public String storageKey;

    public String thumbKey;

    public long originalBytes;

    public long storedBytes;

    public int width;

    public int height;

    /** Seconds, for audio and video. Zero when unknown (no ffprobe available). */
    public int durationSeconds;

    public Instant createdAt = Instant.now();

    public Instant readyAt;

    public MediaAsset() {
    }

    /** Percentage saved by compression, for the upload UI to report honestly. */
    public int savingsPercent() {
        if (originalBytes <= 0 || storedBytes <= 0) return 0;
        return (int) Math.round(100.0 * (originalBytes - storedBytes) / originalBytes);
    }
}
