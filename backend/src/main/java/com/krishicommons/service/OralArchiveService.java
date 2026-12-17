package com.krishicommons.service;

import com.krishicommons.common.ApiException;
import com.krishicommons.domain.Language;
import com.krishicommons.domain.MediaAsset;
import com.krishicommons.domain.OralRecord;
import com.krishicommons.domain.Profile;
import com.krishicommons.dto.Dtos;
import com.krishicommons.repo.LanguageRepository;
import com.krishicommons.repo.MediaAssetRepository;
import com.krishicommons.repo.OralRecordRepository;
import com.krishicommons.repo.ProfileRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * The oral knowledge archive.
 *
 * The rules enforced here are mostly about the speaker rather than the content, because the
 * ethical risk in this feature is not bad agronomy — it is publishing a person. A record
 * cannot be published without a recorded consent confirmation and a note saying what the
 * speaker was told, and the speaker is credited as the holder of the knowledge regardless of
 * who did the recording.
 */
@Service
public class OralArchiveService {

    private final OralRecordRepository records;
    private final MediaAssetRepository media;
    private final LanguageRepository languages;
    private final ProfileRepository profiles;
    private final ContentService content;
    private final AuthService auth;

    public OralArchiveService(OralRecordRepository records, MediaAssetRepository media,
                              LanguageRepository languages, ProfileRepository profiles,
                              ContentService content, AuthService auth) {
        this.records = records;
        this.media = media;
        this.languages = languages;
        this.profiles = profiles;
        this.content = content;
        this.auth = auth;
    }

    @Transactional(readOnly = true)
    public List<Dtos.OralRecordView> search(String q, String status, String language,
                                            String tagSlug) {
        Map<String, Language> index = languageIndex();
        return records.search(safe(q).toLowerCase(Locale.ROOT),
                        status == null ? "published" : safe(status),
                        safe(language), safe(tagSlug))
                .stream()
                .map(r -> view(r, index))
                .toList();
    }

    @Transactional
    public Dtos.OralRecordView get(String id) {
        OralRecord record = records.findById(id)
                .orElseThrow(() -> ApiException.notFound("That recording"));
        record.listenCount = record.listenCount + 1;
        records.save(record);
        return view(record, languageIndex());
    }

    @Transactional(readOnly = true)
    public List<Dtos.OralRecordView> recent() {
        Map<String, Language> index = languageIndex();
        return records.findTop3ByStatusOrderByCreatedAtDesc("published").stream()
                .map(r -> view(r, index))
                .toList();
    }

    @Transactional
    public Dtos.OralRecordView create(Dtos.OralRecordRequest req) {
        Profile contributor = auth.requireProfile();

        String status = notBlank(req.status()) ? req.status() : "draft";
        if (!List.of("draft", "published", "archived").contains(status)) {
            throw ApiException.badRequest("Unknown status: " + status);
        }

        // Publishing a person requires their agreement, on the record.
        if ("published".equals(status)) {
            if (!req.consentConfirmed()) {
                throw ApiException.badRequest(
                        "Confirm that the speaker agreed to this being recorded and published "
                                + "before publishing it.");
            }
            if (!notBlank(req.transcript())) {
                throw ApiException.badRequest(
                        "A published account needs a transcript. Audio alone cannot be searched, "
                                + "translated or quoted, so it would not be findable later.");
            }
        }

        if (notBlank(req.language()) && languages.findById(req.language()).isEmpty()) {
            throw ApiException.badRequest("Unknown language: " + req.language());
        }

        OralRecord record = new OralRecord();
        apply(record, req);
        record.status = status;
        record.recordedByHandle = contributor.handle;
        attachAudio(record, req.audioMediaId());
        record.tags = content.resolveTags(req.tags());
        records.save(record);

        contributor.reputation = contributor.reputation + 20;
        profiles.save(contributor);

        return view(record, languageIndex());
    }

    @Transactional
    public Dtos.OralRecordView update(String id, Dtos.OralRecordRequest req) {
        auth.requireProfile();
        OralRecord record = records.findById(id)
                .orElseThrow(() -> ApiException.notFound("That recording"));

        if ("published".equals(req.status())) {
            if (!req.consentConfirmed() && !record.consentConfirmed) {
                throw ApiException.badRequest(
                        "Confirm the speaker's consent before publishing this account.");
            }
            String transcript = notBlank(req.transcript()) ? req.transcript() : record.transcript;
            if (!notBlank(transcript)) {
                throw ApiException.badRequest("A published account needs a transcript.");
            }
        }

        apply(record, req);
        if (notBlank(req.status())) record.status = req.status();
        attachAudio(record, req.audioMediaId());
        if (req.tags() != null && !req.tags().isEmpty()) {
            record.tags = content.resolveTags(req.tags());
        }
        record.updatedAt = Instant.now();
        records.save(record);
        return view(record, languageIndex());
    }

    private void apply(OralRecord record, Dtos.OralRecordRequest req) {
        if (notBlank(req.title())) record.title = req.title().trim();
        if (req.summary() != null) record.summary = req.summary();
        if (notBlank(req.speakerName())) record.speakerName = req.speakerName().trim();
        if (req.speakerRole() != null) record.speakerRole = blankToNull(req.speakerRole());
        if (req.speakerContext() != null) record.speakerContext = blankToNull(req.speakerContext());
        if (req.state() != null) record.state = blankToNull(req.state());
        if (req.district() != null) record.district = blankToNull(req.district());
        if (notBlank(req.language())) record.language = req.language();
        if (req.transcript() != null) record.transcript = req.transcript();
        if (req.translationLanguage() != null) {
            record.translationLanguage = blankToNull(req.translationLanguage());
        }
        if (req.translation() != null) record.translation = req.translation();
        if (req.recordedOn() != null) record.recordedOn = req.recordedOn();
        if (req.consentConfirmed()) record.consentConfirmed = true;
        if (req.consentNote() != null) record.consentNote = blankToNull(req.consentNote());
    }

    /** Takes the duration from the processed asset rather than trusting the client. */
    private void attachAudio(OralRecord record, String mediaId) {
        if (!notBlank(mediaId)) return;
        MediaAsset asset = media.findById(mediaId)
                .orElseThrow(() -> ApiException.badRequest("That recording upload was not found."));
        if (!"audio".equals(asset.kind)) {
            throw ApiException.badRequest("That upload is not an audio recording.");
        }
        record.audioMediaId = asset.id;
        record.durationSeconds = asset.durationSeconds;
    }

    private Dtos.OralRecordView view(OralRecord r, Map<String, Language> index) {
        Language language = index.get(r.language);
        return new Dtos.OralRecordView(
                r.id, r.title, r.summary,
                r.speakerName, r.speakerRole, r.speakerContext, r.state, r.district,
                r.audioMediaId == null ? null : "/api/v1/media/" + r.audioMediaId,
                r.durationSeconds,
                r.language,
                language == null ? r.language : language.name,
                language == null ? r.language : language.nativeName,
                r.transcript, r.translationLanguage, r.translation,
                r.recordedOn, r.recordedByHandle,
                r.consentConfirmed, r.consentNote,
                r.status, r.listenCount, r.knowledgeCardId,
                Mapper.tags(r.tags),
                r.createdAt);
    }

    @Transactional(readOnly = true)
    public Map<String, Language> languageIndex() {
        return languages.findAll().stream()
                .collect(Collectors.toMap(l -> l.code, Function.identity(), (a, b) -> a));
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
