package com.krishicommons.service;

import com.krishicommons.common.ApiException;
import com.krishicommons.domain.CardTranslation;
import com.krishicommons.domain.KnowledgeCard;
import com.krishicommons.domain.Language;
import com.krishicommons.domain.Profile;
import com.krishicommons.dto.Dtos;
import com.krishicommons.repo.CardTranslationRepository;
import com.krishicommons.repo.KnowledgeCardRepository;
import com.krishicommons.repo.LanguageRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Community translation of knowledge cards.
 *
 * A commons built for India cannot be an English-only archive. Translations are recorded
 * as their own reviewable objects rather than overwriting the original: the English card
 * and the Kannada card both have an author, a reviewer and a history, and a reader can
 * always see which one they are reading.
 */
@Service
public class TranslationService {

    private final CardTranslationRepository translations;
    private final KnowledgeCardRepository cards;
    private final LanguageRepository languages;
    private final NotificationService notifications;
    private final AuthService auth;

    public TranslationService(CardTranslationRepository translations,
                              KnowledgeCardRepository cards, LanguageRepository languages,
                              NotificationService notifications, AuthService auth) {
        this.translations = translations;
        this.cards = cards;
        this.languages = languages;
        this.notifications = notifications;
        this.auth = auth;
    }

    @Transactional(readOnly = true)
    public List<Dtos.LanguageView> languages() {
        return languages.findByActiveTrueOrderByPositionAsc().stream()
                .map(Mapper::language).toList();
    }

    @Transactional(readOnly = true)
    public List<Dtos.TranslationView> forCard(String cardId) {
        Map<String, Language> byCode = languageIndex();
        return translations.findByCardIdOrderByLanguageAsc(cardId).stream()
                .map(t -> Mapper.translation(t, byCode.get(t.language)))
                .toList();
    }

    @Transactional
    public Dtos.TranslationView add(String cardId, Dtos.TranslationRequest req) {
        Profile translator = auth.requireProfile();
        KnowledgeCard card = cards.findById(cardId)
                .orElseThrow(() -> ApiException.notFound("That knowledge card"));

        if (languages.findById(req.language()).isEmpty()) {
            throw ApiException.badRequest("Unknown language: " + req.language());
        }
        if (req.language().equals(card.language)) {
            throw ApiException.badRequest(
                    "This card is already written in that language.");
        }
        if (translations.findByCardIdAndLanguage(cardId, req.language()).isPresent()) {
            throw ApiException.badRequest(
                    "A translation into that language already exists. Edit it instead.");
        }

        CardTranslation translation = new CardTranslation();
        translation.cardId = cardId;
        translation.language = req.language();
        translation.title = req.title().trim();
        translation.summary = req.summary();
        translation.body = req.body();
        translation.translatorHandle = translator.handle;
        translation.status = "draft";
        translations.save(translation);

        if (card.createdBy != null) {
            notifications.notify(card.createdBy.id, "translation_added",
                    "Your knowledge card was translated",
                    translator.displayName + " added a " + req.language().toUpperCase()
                            + " translation of “" + card.title + "”",
                    "/knowledge/" + cardId, translator);
        }

        translator.reputation = translator.reputation + 10;
        return Mapper.translation(translation, languageIndex().get(translation.language));
    }

    /**
     * Edit or review a translation. A translator cannot mark their own work reviewed —
     * a second speaker has to look at it, which is the only safeguard that means anything
     * when nobody on the team reads the language.
     */
    @Transactional
    public Dtos.TranslationView update(String id, Dtos.TranslationRequest req) {
        Profile editor = auth.requireProfile();
        CardTranslation translation = translations.findById(id)
                .orElseThrow(() -> ApiException.notFound("That translation"));

        if (req.title() != null && !req.title().isBlank()) translation.title = req.title().trim();
        if (req.summary() != null) translation.summary = req.summary();
        if (req.body() != null) translation.body = req.body();

        if ("published".equals(req.status())) {
            if (editor.handle.equals(translation.translatorHandle)) {
                throw ApiException.forbidden(
                        "A translation needs a second speaker to review it. Ask another "
                                + "contributor who reads this language to publish it.");
            }
            translation.status = "published";
            translation.reviewedByHandle = editor.handle;
            editor.reputation = editor.reputation + 8;
        } else if ("draft".equals(req.status())) {
            translation.status = "draft";
            translation.reviewedByHandle = null;
        }

        translation.updatedAt = Instant.now();
        translations.save(translation);
        return Mapper.translation(translation, languageIndex().get(translation.language));
    }

    @Transactional(readOnly = true)
    public Map<String, Language> languageIndex() {
        return languages.findAll().stream()
                .collect(Collectors.toMap(l -> l.code, Function.identity(), (a, b) -> a));
    }
}
