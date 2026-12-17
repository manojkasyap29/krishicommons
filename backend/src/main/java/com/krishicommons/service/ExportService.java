package com.krishicommons.service;

import com.krishicommons.common.ApiException;
import com.krishicommons.domain.KnowledgeCard;
import com.krishicommons.domain.KnowledgeCardSource;
import com.krishicommons.domain.Tag;
import com.krishicommons.repo.KnowledgeCardRepository;
import com.krishicommons.repo.KnowledgeCardSourceRepository;
import com.krishicommons.repo.PostRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Open-knowledge export.
 *
 * The PRD commits to an exportable future: if the point is to serve the next generation,
 * the knowledge cannot be locked inside one company's database. Published cards export as
 * Markdown or JSON, carrying their attribution, applicability, evidence level and sources
 * so the context travels with the content.
 *
 * Only published cards export. A draft or an under-review card leaving the platform
 * without its caveats is exactly the failure this project is trying to avoid.
 */
@Service
public class ExportService {

    private static final DateTimeFormatter DATE =
            DateTimeFormatter.ofPattern("d MMMM yyyy").withZone(ZoneId.of("Asia/Kolkata"));

    private final KnowledgeCardRepository cards;
    private final KnowledgeCardSourceRepository sources;
    private final PostRepository posts;

    public ExportService(KnowledgeCardRepository cards, KnowledgeCardSourceRepository sources,
                         PostRepository posts) {
        this.cards = cards;
        this.sources = sources;
        this.posts = posts;
    }

    @Transactional(readOnly = true)
    public String markdown(String cardId) {
        KnowledgeCard card = requirePublished(cardId);
        StringBuilder out = new StringBuilder();

        out.append("# ").append(card.title).append("\n\n");
        out.append("> ").append(card.summary.replace("\n", " ")).append("\n\n");

        out.append("| Field | Value |\n|---|---|\n");
        row(out, "Evidence level", readable(card.evidenceLevel));
        row(out, "Applies to", applicability(card));
        row(out, "Season", card.season == null ? "Not season specific" : readable(card.season));
        if (card.climateNote != null) row(out, "Conditions", card.climateNote);
        row(out, "Version", "v" + card.version);
        row(out, "Last reviewed",
                card.lastReviewedAt == null ? "Not yet reviewed" : DATE.format(card.lastReviewedAt));
        row(out, "Tags", card.tags.stream().map(t -> t.name).sorted().reduce((a, b) -> a + ", " + b)
                .orElse("—"));
        out.append("\n");

        if (card.body != null && !card.body.isBlank()) {
            out.append(card.body.strip()).append("\n\n");
        }

        out.append("## Sources\n\n");
        List<KnowledgeCardSource> list = sources.findByCardId(cardId);
        if (list.isEmpty()) {
            out.append("_No sources recorded._\n\n");
        } else {
            for (KnowledgeCardSource s : list) {
                if (s.postId != null) {
                    String title = posts.findById(s.postId).map(p -> p.title).orElse("Discussion");
                    out.append("- Community discussion: ").append(title)
                            .append(" (Krishi Commons post ").append(s.postId).append(")\n");
                } else if (s.externalUrl != null) {
                    out.append("- ").append(s.citation == null ? "Reference" : s.citation)
                            .append(": ").append(s.externalUrl).append("\n");
                }
            }
            out.append("\n");
        }

        out.append("---\n\n");
        out.append("**Attribution.** Distilled by the Krishi Commons community");
        if (card.createdBy != null) {
            out.append(" from the documented work of ").append(card.createdBy.displayName);
        }
        if (card.reviewedBy != null) {
            out.append(", reviewed by ").append(card.reviewedBy.displayName);
        }
        out.append(".\n\n");
        out.append("**How to cite.** ").append(citation(card)).append("\n\n");
        out.append("**Please keep the context.** This card states where and when it applies and ")
                .append("what evidence stands behind it. Reproducing the guidance without that ")
                .append("context can make it wrong somewhere it was never meant to apply. ")
                .append("It is community knowledge, not official agricultural advice.\n");

        return out.toString();
    }

    @Transactional(readOnly = true)
    public Map<String, Object> json(String cardId) {
        KnowledgeCard card = requirePublished(cardId);

        List<Map<String, Object>> sourceList = new ArrayList<>();
        for (KnowledgeCardSource s : sources.findByCardId(cardId)) {
            Map<String, Object> entry = new LinkedHashMap<>();
            entry.put("type", s.sourceType);
            if (s.postId != null) {
                entry.put("postId", s.postId);
                entry.put("postTitle", posts.findById(s.postId).map(p -> p.title).orElse(null));
            }
            if (s.externalUrl != null) entry.put("url", s.externalUrl);
            entry.put("citation", s.citation);
            sourceList.add(entry);
        }

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("id", card.id);
        out.put("title", card.title);
        out.put("summary", card.summary);
        out.put("body", card.body);
        out.put("evidenceLevel", card.evidenceLevel);
        out.put("status", card.status);
        out.put("version", card.version);
        out.put("language", card.language);

        Map<String, Object> applies = new LinkedHashMap<>();
        applies.put("states", split(card.applicableStates));
        applies.put("districts", split(card.applicableDistricts));
        applies.put("season", card.season);
        applies.put("climateNote", card.climateNote);
        out.put("appliesTo", applies);

        out.put("tags", card.tags.stream()
                .sorted((a, b) -> a.name.compareTo(b.name))
                .map(ExportService::tagMap).toList());
        out.put("sources", sourceList);
        out.put("createdBy", card.createdBy == null ? null : card.createdBy.handle);
        out.put("reviewedBy", card.reviewedBy == null ? null : card.reviewedBy.handle);
        out.put("lastReviewedAt", card.lastReviewedAt);
        out.put("updatedAt", card.updatedAt);
        out.put("citation", citation(card));
        out.put("notice", "Community knowledge from Krishi Commons, not official agricultural "
                + "advice. Keep the applicability and evidence level with the content.");
        return out;
    }

    private static Map<String, Object> tagMap(Tag t) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("slug", t.slug);
        m.put("name", t.name);
        m.put("category", t.category);
        return m;
    }

    private KnowledgeCard requirePublished(String cardId) {
        KnowledgeCard card = cards.findById(cardId)
                .orElseThrow(() -> ApiException.notFound("That knowledge card"));
        if (!"published".equals(card.status)) {
            throw ApiException.forbidden(
                    "Only published cards can be exported. This one is still "
                            + readable(card.status) + ", and its caveats have not been settled.");
        }
        return card;
    }

    private String citation(KnowledgeCard card) {
        String who = card.createdBy == null ? "Krishi Commons community" : card.createdBy.displayName;
        String when = DATE.format(card.lastReviewedAt == null ? card.updatedAt : card.lastReviewedAt);
        return who + " et al. “" + card.title + "” Krishi Commons, v" + card.version
                + ", " + when + ". Applies to " + applicability(card) + ".";
    }

    private static String applicability(KnowledgeCard card) {
        String where = java.util.stream.Stream.of(card.applicableDistricts, card.applicableStates)
                .filter(s -> s != null && !s.isBlank())
                .reduce((a, b) -> a + ", " + b)
                .orElse("no stated restriction");
        return where;
    }

    private static List<String> split(String value) {
        if (value == null || value.isBlank()) return List.of();
        return java.util.Arrays.stream(value.split(",")).map(String::trim)
                .filter(s -> !s.isEmpty()).toList();
    }

    private static void row(StringBuilder out, String key, String value) {
        out.append("| ").append(key).append(" | ").append(value == null ? "—" : value)
                .append(" |\n");
    }

    private static String readable(String token) {
        if (token == null) return "—";
        String spaced = token.replace('_', ' ');
        return spaced.substring(0, 1).toUpperCase() + spaced.substring(1);
    }
}
