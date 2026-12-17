package com.krishicommons.service;

import com.krishicommons.domain.CardTranslation;
import com.krishicommons.domain.Comment;
import com.krishicommons.domain.Community;
import com.krishicommons.domain.GlossaryTerm;
import com.krishicommons.domain.KnowledgeCard;
import com.krishicommons.domain.Language;
import com.krishicommons.domain.Notification;
import com.krishicommons.domain.Organisation;
import com.krishicommons.domain.KnowledgeCardRevision;
import com.krishicommons.domain.KnowledgeCardSource;
import com.krishicommons.domain.MediaAsset;
import com.krishicommons.domain.Post;
import com.krishicommons.domain.Profile;
import com.krishicommons.domain.Report;
import com.krishicommons.domain.Tag;
import com.krishicommons.domain.Vocab;
import com.krishicommons.dto.Dtos;

import java.util.Comparator;
import java.util.List;
import java.util.Set;

/** Entity to DTO translation. Nothing private leaks: there is no phone field on any view. */
public final class Mapper {

    private Mapper() {
    }

    public static Dtos.ProfileView profile(Profile p) {
        if (p == null) return null;
        return new Dtos.ProfileView(p.id, p.handle, p.displayName, p.role, p.state, p.district,
                p.primaryLanguage, p.verificationLevel, p.reputation, p.bio, p.expertise,
                p.organisation, Vocab.isModeratorRole(p.role), p.createdAt);
    }

    public static Dtos.TagView tag(Tag t) {
        return new Dtos.TagView(t.slug, t.name, t.category);
    }

    public static List<Dtos.TagView> tags(Set<Tag> tags) {
        return tags.stream()
                .sorted(Comparator.comparing((Tag t) -> t.category).thenComparing(t -> t.name))
                .map(Mapper::tag)
                .toList();
    }

    public static Dtos.CommunityView community(Community c, boolean joined) {
        return new Dtos.CommunityView(c.id, c.slug, c.name, c.description, c.type, c.parentSlug,
                c.rules, c.imageUrl, c.memberCount, c.postCount, joined);
    }

    public static Dtos.PostView post(Post p, Set<String> votedIds, Set<String> savedIds,
                                     boolean includeBody) {
        return post(p, votedIds, savedIds, Set.of(), includeBody);
    }

    public static Dtos.PostView post(Post p, Set<String> votedIds, Set<String> savedIds,
                                     Set<String> followedIds, boolean includeBody) {
        return new Dtos.PostView(
                p.id, p.type, p.title,
                includeBody ? p.body : excerpt(p.body),
                p.language, p.evidenceLevel, p.season, p.observedOn, p.imageUrl,
                p.mediaKind, p.mediaPosterUrl,
                p.imageWidth, p.imageHeight, p.thumbUrl,
                p.upvotes, p.commentCount, p.viewCount, p.knowledgeCardId, p.createdAt,
                profile(p.author),
                community(p.community, false),
                tags(p.tags),
                votedIds.contains(p.id),
                savedIds.contains(p.id),
                followedIds.contains(p.id));
    }

    public static Dtos.CommentView comment(Comment c, Set<String> votedIds) {
        return new Dtos.CommentView(c.id, c.parentCommentId, c.body, c.signal, c.upvotes,
                c.createdAt, profile(c.author), votedIds.contains(c.id));
    }

    public static Dtos.SourceView source(KnowledgeCardSource s, String title) {
        return new Dtos.SourceView(s.id, s.sourceType, s.postId, s.oralRecordId, title,
                s.externalUrl, s.citation);
    }

    public static Dtos.RevisionView revision(KnowledgeCardRevision r) {
        return new Dtos.RevisionView(r.version, r.title, r.summary, r.editorHandle, r.changeNote,
                r.createdAt);
    }

    public static Dtos.KnowledgeCardView card(KnowledgeCard c,
                                              List<Dtos.SourceView> sources,
                                              List<Dtos.RevisionView> revisions,
                                              boolean saved) {
        return new Dtos.KnowledgeCardView(
                c.id, c.title, c.summary, c.body, c.status, c.evidenceLevel,
                c.applicableStates, c.applicableDistricts, c.climateNote, c.season, c.language,
                c.imageUrl, c.originPostId, c.version, c.viewCount, c.lastReviewedAt,
                c.createdAt, c.updatedAt,
                profile(c.createdBy), profile(c.reviewedBy),
                tags(c.tags), sources, revisions, saved);
    }

    public static Dtos.ReportView report(Report r) {
        return new Dtos.ReportView(r.id, r.reporterHandle, r.targetType, r.targetId, r.targetLabel,
                r.reason, r.details, r.status, r.resolvedBy, r.resolutionNote, r.resolvedAt,
                r.createdAt);
    }

    public static Dtos.MediaView media(MediaAsset m) {
        String base = "/api/v1/media/" + m.id;
        return new Dtos.MediaView(m.id, base, base + "/thumb", m.status, m.kind, m.width, m.height,
                m.durationSeconds, m.originalBytes, m.storedBytes, m.savingsPercent());
    }

    public static Dtos.LanguageView language(Language l) {
        return new Dtos.LanguageView(l.code, l.name, l.nativeName);
    }

    public static Dtos.TranslationView translation(CardTranslation t, Language language) {
        return new Dtos.TranslationView(t.id, t.language,
                language == null ? t.language : language.name,
                language == null ? t.language : language.nativeName,
                t.title, t.summary, t.body, t.translatorHandle, t.reviewedByHandle, t.status,
                t.createdAt, t.updatedAt);
    }

    public static Dtos.NotificationView notification(Notification n) {
        return new Dtos.NotificationView(n.id, n.kind, n.title, n.body, n.link, n.actorHandle,
                n.read, n.createdAt);
    }

    public static Dtos.OrganisationView organisation(Organisation o) {
        return new Dtos.OrganisationView(o.id, o.slug, o.name, o.type, o.description, o.state,
                o.district, o.imageUrl, o.website, o.verificationNote, o.verified, o.memberCount,
                o.createdAt);
    }

    public static Dtos.GlossaryView glossary(GlossaryTerm g, Language language) {
        return new Dtos.GlossaryView(g.id, g.term, g.transliteration, g.language,
                language == null ? g.language : language.name,
                g.standardName, g.scientificName, g.category, g.region, g.notes,
                g.contributedByHandle);
    }

    private static String excerpt(String body) {
        if (body == null) return null;
        String flat = body.replaceAll("\\s+", " ").trim();
        return flat.length() <= 260 ? flat : flat.substring(0, 260) + "…";
    }
}
