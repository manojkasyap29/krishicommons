package com.krishicommons.service;

import com.krishicommons.common.ApiException;
import com.krishicommons.domain.GlossaryTerm;
import com.krishicommons.domain.Profile;
import com.krishicommons.dto.Dtos;
import com.krishicommons.repo.GlossaryTermRepository;
import com.krishicommons.repo.LanguageRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * The local terminology dictionary.
 *
 * Search only works if the words match. A grower who knows a pest by its village name will
 * never reach a card that calls it something else, so recording the local word beside the
 * standard one is what makes the rest of the commons findable — and those words are
 * precisely the part of the knowledge that disappears first.
 */
@Service
public class GlossaryService {

    private static final Set<String> CATEGORIES = Set.of(
            "crop", "pest", "disease", "tool", "practice", "fish", "livestock", "soil", "weather");

    private final GlossaryTermRepository terms;
    private final LanguageRepository languages;
    private final AuthService auth;

    public GlossaryService(GlossaryTermRepository terms, LanguageRepository languages,
                           AuthService auth) {
        this.terms = terms;
        this.languages = languages;
        this.auth = auth;
    }

    @Transactional(readOnly = true)
    public List<Dtos.GlossaryView> search(String q, String category, String language) {
        var index = languages.findAll().stream()
                .collect(java.util.stream.Collectors.toMap(l -> l.code, l -> l, (a, b) -> a));
        return terms.search(safe(q).toLowerCase(Locale.ROOT), safe(category), safe(language))
                .stream()
                .map(t -> Mapper.glossary(t, index.get(t.language)))
                .toList();
    }

    @Transactional
    public Dtos.GlossaryView add(Dtos.GlossaryRequest req) {
        Profile contributor = auth.requireProfile();

        String category = (req.category() == null || req.category().isBlank())
                ? "crop" : req.category();
        if (!CATEGORIES.contains(category)) {
            throw ApiException.badRequest("Unknown category: " + category);
        }
        if (languages.findById(req.language()).isEmpty()) {
            throw ApiException.badRequest("Unknown language: " + req.language());
        }

        GlossaryTerm term = new GlossaryTerm();
        term.term = req.term().trim();
        term.transliteration = blankToNull(req.transliteration());
        term.language = req.language();
        term.standardName = req.standardName().trim();
        term.scientificName = blankToNull(req.scientificName());
        term.category = category;
        term.region = blankToNull(req.region());
        term.notes = blankToNull(req.notes());
        term.contributedByHandle = contributor.handle;
        terms.save(term);

        contributor.reputation = contributor.reputation + 4;
        var index = languages.findAll().stream()
                .collect(java.util.stream.Collectors.toMap(l -> l.code, l -> l, (a, b) -> a));
        return Mapper.glossary(term, index.get(term.language));
    }

    private static String safe(String value) {
        return value == null ? "" : value.trim();
    }

    private static String blankToNull(String value) {
        return (value == null || value.isBlank()) ? null : value.trim();
    }
}
