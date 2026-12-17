package com.krishicommons.service;

import com.krishicommons.common.ApiException;
import com.krishicommons.domain.Comment;
import com.krishicommons.domain.Post;
import com.krishicommons.domain.Profile;
import com.krishicommons.domain.Report;
import com.krishicommons.dto.Dtos;
import com.krishicommons.repo.CardTranslationRepository;
import com.krishicommons.repo.CommentRepository;
import com.krishicommons.repo.CommunityRepository;
import com.krishicommons.repo.GlossaryTermRepository;
import com.krishicommons.repo.KnowledgeCardRepository;
import com.krishicommons.repo.LanguageRepository;
import com.krishicommons.repo.PostRepository;
import com.krishicommons.repo.ProfileRepository;
import com.krishicommons.repo.ReportRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Set;

/** Moderation, profiles, search and the platform counters shown on the home page. */
@Service
public class PlatformService {

    private static final Set<String> REASONS = Set.of(
            "misinformation", "spam_or_promotion", "abusive", "off_topic", "scam", "other");
    private static final Set<String> OUTCOMES = Set.of("reviewing", "actioned", "dismissed");

    private final ReportRepository reports;
    private final PostRepository posts;
    private final CommentRepository comments;
    private final ProfileRepository profiles;
    private final CommunityRepository communities;
    private final KnowledgeCardRepository cards;
    private final GlossaryTermRepository glossaryTerms;
    private final CardTranslationRepository translations;
    private final LanguageRepository languages;
    private final ContentService content;
    private final KnowledgeService knowledge;
    private final GlossaryService glossary;
    private final NotificationService notifications;
    private final AuthService auth;

    public PlatformService(ReportRepository reports, PostRepository posts,
                           CommentRepository comments, ProfileRepository profiles,
                           CommunityRepository communities, KnowledgeCardRepository cards,
                           GlossaryTermRepository glossaryTerms,
                           CardTranslationRepository translations, LanguageRepository languages,
                           ContentService content, KnowledgeService knowledge,
                           GlossaryService glossary, NotificationService notifications,
                           AuthService auth) {
        this.reports = reports;
        this.posts = posts;
        this.comments = comments;
        this.profiles = profiles;
        this.communities = communities;
        this.cards = cards;
        this.glossaryTerms = glossaryTerms;
        this.translations = translations;
        this.languages = languages;
        this.content = content;
        this.knowledge = knowledge;
        this.glossary = glossary;
        this.notifications = notifications;
        this.auth = auth;
    }

    // ---------- moderation ----------

    @Transactional
    public Dtos.ReportView createReport(Dtos.CreateReportRequest req) {
        Profile reporter = auth.requireProfile();
        if (!REASONS.contains(req.reason())) {
            throw ApiException.badRequest("Unknown reason: " + req.reason());
        }

        Report report = new Report();
        report.reporterHandle = reporter.handle;
        report.targetType = req.targetType();
        report.targetId = req.targetId();
        report.targetLabel = labelFor(req.targetType(), req.targetId(), req.targetLabel());
        report.reason = req.reason();
        report.details = req.details();
        reports.save(report);
        return Mapper.report(report);
    }

    @Transactional(readOnly = true)
    public List<Dtos.ReportView> reports(String status) {
        List<Report> list = (status == null || status.isBlank())
                ? reports.findAllByOrderByCreatedAtDesc()
                : reports.findByStatusOrderByCreatedAtDesc(status);
        return list.stream().map(Mapper::report).toList();
    }

    /**
     * Resolving a report can also change what the community sees. "actioned" takes the
     * content out of public view; every decision is attributed and time-stamped.
     */
    @Transactional
    public Dtos.ReportView resolveReport(String id, Dtos.ResolveReportRequest req) {
        Profile moderator = auth.requireModerator("decide a report");
        if (!OUTCOMES.contains(req.status())) {
            throw ApiException.badRequest("Unknown outcome: " + req.status());
        }

        Report report = reports.findById(id).orElseThrow(() -> ApiException.notFound("That report"));
        report.status = req.status();
        report.resolutionNote = req.note();
        report.resolvedBy = moderator.handle;
        report.resolvedAt = Instant.now();
        reports.save(report);

        if ("actioned".equals(req.status())) {
            applyRemoval(report);
        }

        // The person who took the trouble to report hears what was decided.
        profiles.findByHandle(report.reporterHandle).ifPresent(reporter ->
                notifications.notify(reporter.id, "report_resolved",
                        "A report you filed was reviewed",
                        "Outcome: " + req.status()
                                + (req.note() == null || req.note().isBlank()
                                        ? "" : " — " + req.note()),
                        "/moderation", moderator));

        return Mapper.report(report);
    }

    private void applyRemoval(Report report) {
        if ("post".equals(report.targetType)) {
            posts.findById(report.targetId).ifPresent(p -> {
                p.status = "removed";
                posts.save(p);
            });
        } else if ("comment".equals(report.targetType)) {
            comments.findById(report.targetId).ifPresent(c -> {
                c.status = "removed";
                comments.save(c);
                Post parent = c.post;
                if (parent != null) {
                    parent.commentCount = (int) comments.countByPost_IdAndStatus(parent.id, "published");
                    posts.save(parent);
                }
            });
        }
    }

    private String labelFor(String type, String id, String fallback) {
        if ("post".equals(type)) {
            return posts.findById(id).map(p -> p.title).orElse(fallback);
        }
        if ("comment".equals(type)) {
            return comments.findById(id)
                    .map(c -> c.body.length() > 120 ? c.body.substring(0, 120) + "…" : c.body)
                    .orElse(fallback);
        }
        if ("knowledge_card".equals(type)) {
            return cards.findById(id).map(c -> c.title).orElse(fallback);
        }
        return fallback;
    }

    // ---------- profiles ----------

    @Transactional(readOnly = true)
    public Dtos.ProfileView profile(String handle) {
        Profile profile = profiles.findByHandle(handle)
                .orElseThrow(() -> ApiException.notFound("That contributor"));
        return Mapper.profile(profile);
    }

    @Transactional(readOnly = true)
    public List<Dtos.ProfileView> topContributors() {
        return profiles.findTop8ByOrderByReputationDesc().stream().map(Mapper::profile).toList();
    }

    // ---------- search ----------

    /**
     * One query across all three layers. Local terms come first in spirit: if someone
     * searched a village word for a pest, telling them the standard name is what unlocks
     * everything else on the platform.
     */
    @Transactional(readOnly = true)
    public Dtos.SearchResults search(String q) {
        if (q == null || q.trim().length() < 2) {
            return new Dtos.SearchResults(List.of(), List.of(), List.of(), 0);
        }
        var postPage = content.search("", "", "", "", q, false, "useful", 0, 20);
        var cardPage = knowledge.search("published", "", "", q, 0, 20);
        var terms = glossary.search(q, "", "");
        return new Dtos.SearchResults(postPage.items(), cardPage.items(), terms,
                postPage.total() + cardPage.total() + terms.size());
    }

    // ---------- counters ----------

    @Transactional(readOnly = true)
    public Dtos.StatsView stats() {
        long publishedPosts = posts.countByStatus("published");
        long answered = posts.findAll().stream()
                .filter(p -> "published".equals(p.status) && p.commentCount > 0)
                .count();
        long share = publishedPosts == 0 ? 0 : Math.round(100.0 * answered / publishedPosts);

        return new Dtos.StatsView(
                profiles.count(),
                publishedPosts,
                cards.countByStatus("published"),
                communities.count(),
                reports.countByStatus("open"),
                share,
                glossaryTerms.count(),
                translations.countByStatus("published"),
                languages.findByActiveTrueOrderByPositionAsc().size());
    }
}
