package com.krishicommons;

import com.krishicommons.common.ApiException;
import com.krishicommons.config.CurrentUser;
import com.krishicommons.domain.KnowledgeCard;
import com.krishicommons.domain.Post;
import com.krishicommons.domain.Profile;
import com.krishicommons.domain.Vocab;
import com.krishicommons.dto.Dtos;
import com.krishicommons.repo.KnowledgeCardRepository;
import com.krishicommons.repo.PostRepository;
import com.krishicommons.repo.ProfileRepository;
import com.krishicommons.service.AuthService;
import com.krishicommons.service.ContentService;
import com.krishicommons.service.KnowledgeService;
import com.krishicommons.service.OralArchiveService;
import com.krishicommons.service.TranslationService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

/**
 * The rules this platform exists to enforce.
 *
 * Every assertion here corresponds to a claim made in the README: that an evidence label
 * cannot be self-applied, that a published card always carries a source, that a translator
 * cannot approve their own work, that a recorded account cannot be published without
 * consent, and that popularity never moves an evidence level. Those are the product. If
 * one of them silently stops holding, the rest of the build is a forum with extra steps.
 *
 * These run against the seeded H2 database, calling the service layer directly with
 * {@link CurrentUser} set — the same thing {@code AuthFilter} does per request.
 */
@SpringBootTest
class KnowledgeLayerInvariantsTest {

    @Autowired AuthService auth;
    @Autowired KnowledgeService knowledge;
    @Autowired TranslationService translations;
    @Autowired OralArchiveService oralArchive;
    @Autowired ContentService content;
    @Autowired ProfileRepository profiles;
    @Autowired PostRepository posts;
    @Autowired KnowledgeCardRepository cards;

    /** A KVK scientist — one of the roles trusted with the knowledge layer. */
    private static final String MODERATOR = "dr_anita_kvk";
    /** A farmer — a full contributor, but not a reviewer. */
    private static final String CONTRIBUTOR = "ramesh_kolar";
    private static final String OTHER_CONTRIBUTOR = "priya_terrace";

    private Profile signInAs(String handle) {
        Profile profile = profiles.findByHandle(handle)
                .orElseThrow(() -> new AssertionError("Seed profile missing: " + handle));
        CurrentUser.set(profile.id);
        return profile;
    }

    @AfterEach
    void signOut() {
        CurrentUser.clear();
    }

    private Post anUnconvertedPost() {
        return posts.findAll().stream()
                .filter(p -> p.knowledgeCardId == null)
                .filter(p -> "published".equals(p.status))
                .findFirst()
                .orElseThrow(() -> new AssertionError("Seed has no convertible post"));
    }

    private Dtos.ConvertToCardRequest conversionRequest() {
        return new Dtos.ConvertToCardRequest(
                "Test card from a discussion",
                "A one-paragraph summary standing in for the distilled guidance.",
                "Body text.", "Karnataka", "Kolar", "Semi-arid, eastern dry zone",
                "kharif", Vocab.COMMUNITY_CONFIRMED, "under_review",
                List.of(), List.of(), "Created by an invariant test.");
    }

    // ---------------------------------------------------------------- evidence authority

    @Test
    @DisplayName("A contributor cannot distil a discussion into a knowledge card")
    void contributorCannotDistilAPost() {
        signInAs(CONTRIBUTOR);
        Post post = anUnconvertedPost();

        ApiException thrown = catchThrowableOfType(
                () -> knowledge.convertFromPost(post.id, conversionRequest()),
                ApiException.class);

        assertThat(thrown).isNotNull();
        assertThat(thrown.status()).isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    @DisplayName("A KVK scientist can distil a discussion into a knowledge card")
    void moderatorCanDistilAPost() {
        Profile moderator = signInAs(MODERATOR);
        assertThat(auth.isModerator(moderator)).isTrue();
        Post post = anUnconvertedPost();

        Dtos.KnowledgeCardView card = knowledge.convertFromPost(post.id, conversionRequest());

        assertThat(card.id()).isNotBlank();
        assertThat(card.status()).isEqualTo("under_review");
    }

    @Test
    @DisplayName("A contributor cannot edit a card or set its evidence level")
    void contributorCannotRelabelACard() {
        KnowledgeCard existing = cards.findAll().stream().findFirst()
                .orElseThrow(() -> new AssertionError("Seed has no cards"));
        String labelBefore = existing.evidenceLevel;

        signInAs(CONTRIBUTOR);
        ApiException thrown = catchThrowableOfType(
                () -> knowledge.update(existing.id, new Dtos.UpdateCardRequest(
                        null, null, null, Vocab.RESEARCH_BACKED, "published",
                        null, null, null, "Self-promoted.")),
                ApiException.class);

        assertThat(thrown).isNotNull();
        assertThat(thrown.status()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(cards.findById(existing.id).orElseThrow().evidenceLevel)
                .isEqualTo(labelBefore);
    }

    @Test
    @DisplayName("Signing in cannot raise the role of an existing profile")
    void signInCannotEscalateRole() {
        Profile before = profiles.findByHandle(CONTRIBUTOR).orElseThrow();
        assertThat(Vocab.isModeratorRole(before.role)).isFalse();

        auth.login(new Dtos.LoginRequest(CONTRIBUTOR, null, "kvk_staff", null, null, null));

        assertThat(profiles.findByHandle(CONTRIBUTOR).orElseThrow().role)
                .isEqualTo(before.role);
    }

    // ---------------------------------------------------------------- sourcing

    @Test
    @DisplayName("A card cannot be published without at least one source")
    void publishingNeedsASource() {
        Profile moderator = signInAs(MODERATOR);

        KnowledgeCard sourceless = new KnowledgeCard();
        sourceless.title = "A claim with nothing behind it";
        sourceless.summary = "Deliberately created with no citation.";
        sourceless.status = "draft";
        sourceless.createdBy = moderator;
        sourceless = cards.save(sourceless);

        String id = sourceless.id;
        assertThatThrownBy(() -> knowledge.update(id, new Dtos.UpdateCardRequest(
                null, null, null, null, "published", null, null, null, "Try to publish.")))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("source");

        assertThat(cards.findById(id).orElseThrow().status).isEqualTo("draft");
    }

    // ---------------------------------------------------------------- translation review

    @Test
    @DisplayName("A translator cannot approve their own translation")
    void translatorCannotReviewOwnWork() {
        // A card of its own, so this does not collide with a seeded translation.
        Profile moderator = signInAs(MODERATOR);
        KnowledgeCard fresh = new KnowledgeCard();
        fresh.title = "A card awaiting translation";
        fresh.summary = "Exists so the translation review rule can be tested in isolation.";
        fresh.status = "published";
        fresh.createdBy = moderator;
        KnowledgeCard card = cards.save(fresh);

        signInAs(CONTRIBUTOR);
        Dtos.TranslationView draft = translations.add(card.id, new Dtos.TranslationRequest(
                "kn", "ಪರೀಕ್ಷಾ ಶೀರ್ಷಿಕೆ", "ಸಾರಾಂಶ", "ವಿವರ", "draft"));

        ApiException thrown = catchThrowableOfType(
                () -> translations.update(draft.id(), new Dtos.TranslationRequest(
                        "kn", "ಪರೀಕ್ಷಾ ಶೀರ್ಷಿಕೆ", "ಸಾರಾಂಶ", "ವಿವರ", "published")),
                ApiException.class);

        assertThat(thrown).isNotNull();
        assertThat(thrown.status()).isEqualTo(HttpStatus.FORBIDDEN);

        // And a second speaker can.
        signInAs(OTHER_CONTRIBUTOR);
        Dtos.TranslationView reviewed = translations.update(draft.id(),
                new Dtos.TranslationRequest("kn", "ಪರೀಕ್ಷಾ ಶೀರ್ಷಿಕೆ", "ಸಾರಾಂಶ", "ವಿವರ",
                        "published"));
        assertThat(reviewed.status()).isEqualTo("published");
    }

    // ---------------------------------------------------------------- consent

    @Test
    @DisplayName("A recorded account cannot be published without recorded consent")
    void oralAccountNeedsConsentToPublish() {
        signInAs(CONTRIBUTOR);

        ApiException thrown = catchThrowableOfType(
                () -> oralArchive.create(new Dtos.OralRecordRequest(
                        "An elder on reading the pre-monsoon sky",
                        "Summary.", "Elder speaker", "Farmer", "Context",
                        "Karnataka", "Kolar", null, "kn",
                        "A transcript long enough to be publishable.",
                        null, null, null,
                        false, null, List.of(), "published")),
                ApiException.class);

        assertThat(thrown).isNotNull();
        assertThat(thrown.status()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(thrown.getMessage()).contains("agreed");
    }

    // ---------------------------------------------------------------- popularity

    @Test
    @DisplayName("A vote does not change a post's evidence level")
    void votingDoesNotMoveTheEvidenceLabel() {
        signInAs(CONTRIBUTOR);
        Post post = anUnconvertedPost();
        String labelBefore = post.evidenceLevel;

        content.votePost(post.id);

        Post after = posts.findById(post.id).orElseThrow();
        assertThat(after.evidenceLevel).isEqualTo(labelBefore);
    }
}
