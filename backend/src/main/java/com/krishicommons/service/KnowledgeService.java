package com.krishicommons.service;

import com.krishicommons.common.ApiException;
import com.krishicommons.domain.KnowledgeCard;
import com.krishicommons.domain.KnowledgeCardRevision;
import com.krishicommons.domain.KnowledgeCardSource;
import com.krishicommons.domain.OralRecord;
import com.krishicommons.domain.Post;
import com.krishicommons.domain.Profile;
import com.krishicommons.domain.Vocab;
import com.krishicommons.dto.Dtos;
import com.krishicommons.repo.KnowledgeCardRepository;
import com.krishicommons.repo.KnowledgeCardRevisionRepository;
import com.krishicommons.repo.KnowledgeCardSourceRepository;
import com.krishicommons.repo.OralRecordRepository;
import com.krishicommons.repo.PostRepository;
import com.krishicommons.repo.ProfileRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * The knowledge layer. This is the part that separates the product from a forum: a thread
 * that proved useful becomes a card with stated applicability, cited sources and a full
 * revision history, and the originating discussion stays linked as its lineage.
 */
@Service
public class KnowledgeService {

    private final KnowledgeCardRepository cards;
    private final KnowledgeCardSourceRepository sources;
    private final KnowledgeCardRevisionRepository revisions;
    private final PostRepository posts;
    private final OralRecordRepository oralRecords;
    private final ProfileRepository profiles;
    private final ContentService content;
    private final NotificationService notifications;
    private final AuthService auth;

    public KnowledgeService(KnowledgeCardRepository cards, KnowledgeCardSourceRepository sources,
                            KnowledgeCardRevisionRepository revisions, PostRepository posts,
                            OralRecordRepository oralRecords,
                            ProfileRepository profiles, ContentService content,
                            NotificationService notifications, AuthService auth) {
        this.cards = cards;
        this.sources = sources;
        this.revisions = revisions;
        this.posts = posts;
        this.oralRecords = oralRecords;
        this.profiles = profiles;
        this.content = content;
        this.notifications = notifications;
        this.auth = auth;
    }

    @Transactional(readOnly = true)
    public Dtos.PageView<Dtos.KnowledgeCardView> search(String status, String evidence,
                                                        String tagSlug, String q,
                                                        int page, int size) {
        Pageable pageable = PageRequest.of(Math.max(0, page), size <= 0 ? 12 : Math.min(size, 50),
                Sort.by(Sort.Direction.DESC, "updatedAt"));
        Page<KnowledgeCard> result = cards.search(safe(status), safe(evidence), safe(tagSlug),
                safe(q).toLowerCase(Locale.ROOT), pageable);

        Set<String> savedIds = content.savedIds("knowledge_card");
        List<Dtos.KnowledgeCardView> items = result.getContent().stream()
                .map(c -> Mapper.card(c, List.of(), List.of(), savedIds.contains(c.id)))
                .toList();

        return new Dtos.PageView<>(items, result.getNumber(), result.getSize(),
                result.getTotalElements(), result.getTotalPages(), result.hasNext());
    }

    @Transactional
    public Dtos.KnowledgeCardView get(String id) {
        KnowledgeCard card = cards.findById(id)
                .orElseThrow(() -> ApiException.notFound("That knowledge card"));
        card.viewCount = card.viewCount + 1;
        cards.save(card);
        return detailed(card);
    }

    @Transactional(readOnly = true)
    public List<Dtos.KnowledgeCardView> featured() {
        Set<String> savedIds = content.savedIds("knowledge_card");
        return cards.findTop4ByStatusOrderByViewCountDesc("published").stream()
                .map(c -> Mapper.card(c, List.of(), List.of(), savedIds.contains(c.id)))
                .toList();
    }

    /**
     * The reader's own shelf. Saving is private: it changes nothing about how a card
     * ranks for anyone else, which is what keeps it usable as a genuine bookmark rather
     * than a signal people feel watched for using.
     */
    @Transactional(readOnly = true)
    public List<Dtos.KnowledgeCardView> saved() {
        Set<String> ids = content.savedIds("knowledge_card");
        if (ids.isEmpty()) return List.of();
        return cards.findAllById(ids).stream()
                .map(c -> Mapper.card(c, List.of(), List.of(), true))
                .toList();
    }

    /**
     * Turn a discussion into a card. The originating post is recorded both as the card's
     * lineage and as its first citation, so a reader can always trace a claim back to the
     * field note it came from.
     */
    @Transactional
    public Dtos.KnowledgeCardView convertFromPost(String postId, Dtos.ConvertToCardRequest req) {
        Profile editor = auth.requireModerator("distil a discussion into a knowledge card");
        Post post = posts.findById(postId).orElseThrow(() -> ApiException.notFound("That post"));

        if (post.knowledgeCardId != null) {
            throw ApiException.badRequest("This thread has already been converted into a card.");
        }

        String status = notBlank(req.status()) ? req.status() : "under_review";
        if (!Vocab.CARD_STATUSES.contains(status)) {
            throw ApiException.badRequest("Unknown card status: " + status);
        }
        String evidence = notBlank(req.evidenceLevel()) ? req.evidenceLevel() : Vocab.COMMUNITY_CONFIRMED;
        if (!Vocab.EVIDENCE_LEVELS.contains(evidence)) {
            throw ApiException.badRequest("Unknown evidence level: " + evidence);
        }
        if ("published".equals(status) && (req.externalSources() == null || req.externalSources().isEmpty())
                && post.id == null) {
            throw ApiException.badRequest("A published card needs at least one source.");
        }

        KnowledgeCard card = new KnowledgeCard();
        card.title = req.title().trim();
        card.summary = req.summary().trim();
        card.body = req.body();
        card.status = status;
        card.evidenceLevel = evidence;
        card.applicableStates = blankToNull(req.applicableStates());
        card.applicableDistricts = blankToNull(req.applicableDistricts());
        card.climateNote = blankToNull(req.climateNote());
        card.season = blankToNull(req.season());
        card.language = post.language;
        card.imageUrl = post.imageUrl;
        card.originPostId = post.id;
        card.createdBy = editor;
        card.version = 1;

        if (req.tags() != null && !req.tags().isEmpty()) {
            card.tags = content.resolveTags(req.tags());
        } else {
            card.tags.addAll(post.tags);
        }

        if ("published".equals(status)) {
            card.reviewedBy = editor;
            card.lastReviewedAt = Instant.now();
        }
        cards.save(card);

        sources.save(new KnowledgeCardSource(card.id, "internal_post", post.id, null,
                "Field discussion: " + post.title));
        if (req.externalSources() != null) {
            for (String url : req.externalSources()) {
                if (url == null || url.isBlank()) continue;
                sources.save(new KnowledgeCardSource(card.id, "external_url", null, url.trim(),
                        "External reference"));
            }
        }

        revisions.save(new KnowledgeCardRevision(card.id, 1, card.title, card.summary, card.body,
                editor.handle,
                notBlank(req.changeNote()) ? req.changeNote()
                        : "Created from discussion “" + post.title + "”"));

        post.knowledgeCardId = card.id;
        posts.save(post);

        // The person whose field note this came from should hear about it first.
        notifications.notify(post.author.id, "card_created",
                "Your post became a knowledge card",
                "“" + post.title + "” was distilled into “" + card.title + "”",
                "/knowledge/" + card.id, editor);

        editor.reputation = editor.reputation + 15;
        profiles.save(editor);

        return detailed(card);
    }

    /**
     * Distil a recorded account into a knowledge card.
     *
     * The same workflow as converting a discussion, with one difference that matters: the
     * citation credits the speaker, not the contributor who did the recording. The knowledge
     * belongs to the person who held it.
     */
    @Transactional
    public Dtos.KnowledgeCardView convertFromOral(String recordId, Dtos.ConvertToCardRequest req) {
        Profile editor = auth.requireModerator("distil a recorded account into a knowledge card");
        OralRecord record = oralRecords.findById(recordId)
                .orElseThrow(() -> ApiException.notFound("That recording"));

        if (record.knowledgeCardId != null) {
            throw ApiException.badRequest("This account has already been distilled into a card.");
        }
        if (!"published".equals(record.status)) {
            throw ApiException.badRequest(
                    "Publish the account in the archive before distilling it, so the card can "
                            + "cite something a reader is able to listen to.");
        }

        String status = notBlank(req.status()) ? req.status() : "under_review";
        if (!Vocab.CARD_STATUSES.contains(status)) {
            throw ApiException.badRequest("Unknown card status: " + status);
        }
        String evidence = notBlank(req.evidenceLevel()) ? req.evidenceLevel() : Vocab.FIELD_EXPERIENCE;
        if (!Vocab.EVIDENCE_LEVELS.contains(evidence)) {
            throw ApiException.badRequest("Unknown evidence level: " + evidence);
        }

        KnowledgeCard card = new KnowledgeCard();
        card.title = req.title().trim();
        card.summary = req.summary().trim();
        card.body = req.body();
        card.status = status;
        card.evidenceLevel = evidence;
        card.applicableStates = notBlank(req.applicableStates()) ? req.applicableStates() : record.state;
        card.applicableDistricts =
                notBlank(req.applicableDistricts()) ? req.applicableDistricts() : record.district;
        card.climateNote = blankToNull(req.climateNote());
        card.season = blankToNull(req.season());
        card.language = record.translationLanguage != null ? record.translationLanguage : record.language;
        card.createdBy = editor;
        card.version = 1;

        if (req.tags() != null && !req.tags().isEmpty()) {
            card.tags = content.resolveTags(req.tags());
        } else {
            card.tags.addAll(record.tags);
        }
        if ("published".equals(status)) {
            card.reviewedBy = editor;
            card.lastReviewedAt = Instant.now();
        }
        cards.save(card);

        sources.save(KnowledgeCardSource.fromOralRecord(card.id, record.id,
                "Oral account by " + record.speakerName
                        + (record.speakerContext == null ? "" : " — " + record.speakerContext)));
        if (req.externalSources() != null) {
            for (String url : req.externalSources()) {
                if (url == null || url.isBlank()) continue;
                sources.save(new KnowledgeCardSource(card.id, "external_url", null, url.trim(),
                        "External reference"));
            }
        }

        revisions.save(new KnowledgeCardRevision(card.id, 1, card.title, card.summary, card.body,
                editor.handle,
                notBlank(req.changeNote()) ? req.changeNote()
                        : "Distilled from the recorded account of " + record.speakerName));

        record.knowledgeCardId = card.id;
        oralRecords.save(record);

        profiles.findByHandle(record.recordedByHandle).ifPresent(contributor ->
                notifications.notify(contributor.id, "card_created",
                        "A recording you contributed became a knowledge card",
                        "The account you recorded from " + record.speakerName
                                + " was distilled into “" + card.title + "”.",
                        "/knowledge/" + card.id, editor));

        editor.reputation = editor.reputation + 15;
        profiles.save(editor);

        return detailed(card);
    }

    @Transactional
    public Dtos.KnowledgeCardView update(String id, Dtos.UpdateCardRequest req) {
        Profile editor = auth.requireModerator("edit or publish a knowledge card");
        KnowledgeCard card = cards.findById(id)
                .orElseThrow(() -> ApiException.notFound("That knowledge card"));

        if (notBlank(req.title())) card.title = req.title().trim();
        if (notBlank(req.summary())) card.summary = req.summary().trim();
        if (req.body() != null) card.body = req.body();
        if (notBlank(req.applicableStates())) card.applicableStates = req.applicableStates();
        if (notBlank(req.applicableDistricts())) card.applicableDistricts = req.applicableDistricts();
        if (notBlank(req.climateNote())) card.climateNote = req.climateNote();

        if (notBlank(req.evidenceLevel())) {
            if (!Vocab.EVIDENCE_LEVELS.contains(req.evidenceLevel())) {
                throw ApiException.badRequest("Unknown evidence level: " + req.evidenceLevel());
            }
            card.evidenceLevel = req.evidenceLevel();
        }
        if (notBlank(req.status())) {
            if (!Vocab.CARD_STATUSES.contains(req.status())) {
                throw ApiException.badRequest("Unknown card status: " + req.status());
            }
            if ("published".equals(req.status()) && sources.countByCardId(card.id) == 0) {
                throw ApiException.badRequest("A published card needs at least one source.");
            }
            boolean newlyPublished = "published".equals(req.status())
                    && !"published".equals(card.status);
            card.status = req.status();
            if ("published".equals(req.status())) {
                card.reviewedBy = editor;
                card.lastReviewedAt = Instant.now();
            }
            if (newlyPublished && card.createdBy != null) {
                notifications.notify(card.createdBy.id, "card_published",
                        "A card you authored is now published",
                        "“" + card.title + "” passed review and is live in the "
                                + "knowledge base.",
                        "/knowledge/" + card.id, editor);
            }
        }

        card.version = card.version + 1;
        card.updatedAt = Instant.now();
        cards.save(card);

        revisions.save(new KnowledgeCardRevision(card.id, card.version, card.title, card.summary,
                card.body, editor.handle,
                notBlank(req.changeNote()) ? req.changeNote() : "Edited"));

        editor.reputation = editor.reputation + 5;
        profiles.save(editor);

        return detailed(card);
    }

    private Dtos.KnowledgeCardView detailed(KnowledgeCard card) {
        List<Dtos.SourceView> sourceViews = new ArrayList<>();
        for (KnowledgeCardSource s : sources.findByCardId(card.id)) {
            String title = null;
            if (s.postId != null) {
                title = posts.findById(s.postId).map(p -> p.title).orElse(null);
            } else if (s.oralRecordId != null) {
                title = oralRecords.findById(s.oralRecordId)
                        .map(r -> r.title + " — " + r.speakerName).orElse(null);
            }
            sourceViews.add(Mapper.source(s, title));
        }

        List<Dtos.RevisionView> revisionViews = revisions.findByCardIdOrderByVersionDesc(card.id)
                .stream().map(Mapper::revision).toList();

        boolean saved = content.savedIds("knowledge_card").contains(card.id);
        return Mapper.card(card, sourceViews, revisionViews, saved);
    }

    private static String safe(String value) {
        return value == null ? "" : value.trim();
    }

    private static boolean notBlank(String value) {
        return value != null && !value.isBlank();
    }

    private static String blankToNull(String value) {
        return notBlank(value) ? value.trim() : null;
    }
}
