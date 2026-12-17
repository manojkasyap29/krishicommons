package com.krishicommons.service;

import com.krishicommons.domain.KnowledgeCard;
import com.krishicommons.domain.Post;
import com.krishicommons.domain.Tag;
import com.krishicommons.dto.Dtos;
import com.krishicommons.repo.CardTranslationRepository;
import com.krishicommons.repo.KnowledgeCardRepository;
import com.krishicommons.repo.PostRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The knowledge-gaps board.
 *
 * Most platforms only show what they have. A commons is more useful when it is honest
 * about what it does not: questions nobody answered, topics people keep asking about with
 * no card behind them, cards stuck in review, and knowledge that exists in only one
 * language. These are work items, and naming them is how a community fills them.
 */
@Service
public class GapsService {

    private final PostRepository posts;
    private final KnowledgeCardRepository cards;
    private final CardTranslationRepository translations;
    private final ContentService content;

    public GapsService(PostRepository posts, KnowledgeCardRepository cards,
                       CardTranslationRepository translations, ContentService content) {
        this.posts = posts;
        this.cards = cards;
        this.translations = translations;
        this.content = content;
    }

    @Transactional(readOnly = true)
    public Dtos.GapsView gaps() {
        Set<String> votedIds = content.votedIds("post");
        Set<String> savedIds = content.savedIds("post");
        Set<String> followedIds = content.followedIds();

        List<Dtos.PostView> unanswered = posts.findUnansweredQuestions(PageRequest.of(0, 10))
                .stream()
                .map(p -> Mapper.post(p, votedIds, savedIds, followedIds, false))
                .toList();

        return new Dtos.GapsView(unanswered, uncoveredTopics(), awaitingReview(),
                needsTranslation());
    }

    /**
     * Topics people ask about that no published card covers. Counted from the tags on
     * question posts, minus every tag already carried by a published card.
     */
    private List<Dtos.TopicGap> uncoveredTopics() {
        Set<String> covered = new HashSet<>();
        for (KnowledgeCard card : cards.findByStatusOrderByUpdatedAtDesc("published")) {
            for (Tag tag : card.tags) {
                covered.add(tag.slug);
            }
        }

        Map<String, Tag> tagById = new HashMap<>();
        Map<String, long[]> counts = new HashMap<>();   // [asked, answered]

        for (Post question : posts.findByTypeAndStatusOrderByCreatedAtDesc("question", "published")) {
            for (Tag tag : question.tags) {
                if (covered.contains(tag.slug)) continue;
                // Location and season tags are context, not topics — a gap in "Kolar"
                // is not something anyone can go and write a card about.
                if ("location".equals(tag.category) || "season".equals(tag.category)) continue;

                tagById.put(tag.slug, tag);
                long[] c = counts.computeIfAbsent(tag.slug, k -> new long[2]);
                c[0]++;
                if (question.commentCount > 0) c[1]++;
            }
        }

        List<Dtos.TopicGap> out = new ArrayList<>();
        counts.forEach((slug, c) -> {
            Tag tag = tagById.get(slug);
            out.add(new Dtos.TopicGap(slug, tag.name, tag.category, c[0], c[1]));
        });

        out.sort(Comparator.comparingLong(Dtos.TopicGap::questionCount).reversed());
        return out.size() > 12 ? out.subList(0, 12) : out;
    }

    private List<Dtos.KnowledgeCardView> awaitingReview() {
        Set<String> savedIds = content.savedIds("knowledge_card");
        return cards.findByStatusOrderByUpdatedAtDesc("under_review").stream()
                .map(c -> Mapper.card(c, List.of(), List.of(), savedIds.contains(c.id)))
                .toList();
    }

    /** Published cards that exist in only one language. */
    private List<Dtos.KnowledgeCardView> needsTranslation() {
        Set<String> savedIds = content.savedIds("knowledge_card");
        List<Dtos.KnowledgeCardView> out = new ArrayList<>();

        for (KnowledgeCard card : cards.findByStatusOrderByUpdatedAtDesc("published")) {
            boolean hasPublishedTranslation = translations.findByCardIdOrderByLanguageAsc(card.id)
                    .stream().anyMatch(t -> "published".equals(t.status));
            if (!hasPublishedTranslation) {
                out.add(Mapper.card(card, List.of(), List.of(), savedIds.contains(card.id)));
            }
        }
        return out.size() > 8 ? out.subList(0, 8) : out;
    }
}
