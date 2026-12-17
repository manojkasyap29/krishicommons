package com.krishicommons.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/**
 * Every value that crosses the API boundary. Entities are never serialized directly —
 * that is what keeps the phone number and other private columns off the wire.
 */
public final class Dtos {

    private Dtos() {
    }

    // ---------- reads ----------

    public record ProfileView(
            String id,
            String handle,
            String displayName,
            String role,
            String state,
            String district,
            String primaryLanguage,
            String verificationLevel,
            int reputation,
            String bio,
            String expertise,
            String organisation,
            boolean canModerate,
            Instant createdAt) {
    }

    public record TagView(String slug, String name, String category) {
    }

    public record CommunityView(
            String id,
            String slug,
            String name,
            String description,
            String type,
            String parentSlug,
            String rules,
            String imageUrl,
            int memberCount,
            int postCount,
            boolean joined) {
    }

    public record PostView(
            String id,
            String type,
            String title,
            String body,
            String language,
            String evidenceLevel,
            String season,
            LocalDate observedOn,
            String imageUrl,
            String mediaKind,
            String mediaPosterUrl,
            Integer imageWidth,
            Integer imageHeight,
            String thumbUrl,
            int upvotes,
            int commentCount,
            int viewCount,
            String knowledgeCardId,
            Instant createdAt,
            ProfileView author,
            CommunityView community,
            List<TagView> tags,
            boolean voted,
            boolean saved,
            boolean following) {
    }

    public record CommentView(
            String id,
            String parentCommentId,
            String body,
            String signal,
            int upvotes,
            Instant createdAt,
            ProfileView author,
            boolean voted) {
    }

    public record SourceView(
            String id,
            String sourceType,
            String postId,
            String oralRecordId,
            String postTitle,
            String externalUrl,
            String citation) {
    }

    public record RevisionView(
            int version,
            String title,
            String summary,
            String editorHandle,
            String changeNote,
            Instant createdAt) {
    }

    public record KnowledgeCardView(
            String id,
            String title,
            String summary,
            String body,
            String status,
            String evidenceLevel,
            String applicableStates,
            String applicableDistricts,
            String climateNote,
            String season,
            String language,
            String imageUrl,
            String originPostId,
            int version,
            int viewCount,
            Instant lastReviewedAt,
            Instant createdAt,
            Instant updatedAt,
            ProfileView createdBy,
            ProfileView reviewedBy,
            List<TagView> tags,
            List<SourceView> sources,
            List<RevisionView> revisions,
            boolean saved) {
    }

    public record ReportView(
            String id,
            String reporterHandle,
            String targetType,
            String targetId,
            String targetLabel,
            String reason,
            String details,
            String status,
            String resolvedBy,
            String resolutionNote,
            Instant resolvedAt,
            Instant createdAt) {
    }

    public record MediaView(
            String id,
            String url,
            String thumbUrl,
            String status,
            String kind,
            int width,
            int height,
            int durationSeconds,
            long originalBytes,
            long storedBytes,
            int savingsPercent) {
    }

    public record PageView<T>(
            List<T> items,
            int page,
            int size,
            long total,
            int totalPages,
            boolean hasNext) {
    }

    public record AuthResponse(String token, ProfileView profile) {
    }

    public record OtpResponse(boolean sent, String message, String devCode) {
    }

    public record StatsView(
            long contributors,
            long posts,
            long knowledgeCards,
            long communities,
            long openReports,
            long answeredShare,
            long glossaryTerms,
            long translations,
            long languages) {
    }

    public record VoteResponse(int upvotes, boolean voted) {
    }

    public record SaveResponse(boolean saved) {
    }

    public record SearchResults(List<PostView> posts, List<KnowledgeCardView> cards,
                                List<GlossaryView> terms, long total) {
    }

    // ---------- languages and translation ----------

    public record LanguageView(String code, String name, String nativeName) {
    }

    public record TranslationView(
            String id,
            String language,
            String languageName,
            String nativeName,
            String title,
            String summary,
            String body,
            String translatorHandle,
            String reviewedByHandle,
            String status,
            Instant createdAt,
            Instant updatedAt) {
    }

    // ---------- notifications ----------

    public record NotificationView(
            String id,
            String kind,
            String title,
            String body,
            String link,
            String actorHandle,
            boolean read,
            Instant createdAt) {
    }

    public record UnreadCount(long unread) {
    }

    public record FollowResponse(boolean following) {
    }

    // ---------- organisations ----------

    public record OrganisationView(
            String id,
            String slug,
            String name,
            String type,
            String description,
            String state,
            String district,
            String imageUrl,
            String website,
            String verificationNote,
            boolean verified,
            int memberCount,
            Instant createdAt) {
    }

    public record OrgMemberView(ProfileView profile, String role, String title) {
    }

    public record OrganisationDetail(
            OrganisationView organisation,
            List<OrgMemberView> members,
            List<PostView> posts) {
    }

    // ---------- glossary ----------

    public record GlossaryView(
            String id,
            String term,
            String transliteration,
            String language,
            String languageName,
            String standardName,
            String scientificName,
            String category,
            String region,
            String notes,
            String contributedByHandle) {
    }

    // ---------- knowledge gaps ----------

    public record TopicGap(
            String tagSlug,
            String tagName,
            String category,
            long questionCount,
            long answeredCount) {
    }

    public record GapsView(
            List<PostView> unanswered,
            List<TopicGap> uncoveredTopics,
            List<KnowledgeCardView> awaitingReview,
            List<KnowledgeCardView> needsTranslation) {
    }

    // ---------- oral knowledge archive ----------

    public record OralRecordView(
            String id,
            String title,
            String summary,
            String speakerName,
            String speakerRole,
            String speakerContext,
            String state,
            String district,
            String audioUrl,
            int durationSeconds,
            String language,
            String languageName,
            String nativeName,
            String transcript,
            String translationLanguage,
            String translation,
            LocalDate recordedOn,
            String recordedByHandle,
            boolean consentConfirmed,
            String consentNote,
            String status,
            int listenCount,
            String knowledgeCardId,
            List<TagView> tags,
            Instant createdAt) {
    }

    public record OralRecordRequest(
            @NotBlank(message = "Give the account a title") String title,
            String summary,
            @NotBlank(message = "Name the person speaking") String speakerName,
            String speakerRole,
            String speakerContext,
            String state,
            String district,
            String audioMediaId,
            String language,
            String transcript,
            String translationLanguage,
            String translation,
            LocalDate recordedOn,
            boolean consentConfirmed,
            String consentNote,
            List<String> tags,
            String status) {
    }

    // ---------- new write requests ----------

    public record TranslationRequest(
            @NotBlank(message = "Pick a language") String language,
            @NotBlank(message = "Add a translated title") String title,
            String summary,
            String body,
            String status) {
    }

    public record GlossaryRequest(
            @NotBlank(message = "Enter the local term") String term,
            String transliteration,
            @NotBlank(message = "Pick a language") String language,
            @NotBlank(message = "Enter the standard name") String standardName,
            String scientificName,
            String category,
            String region,
            String notes) {
    }

    // ---------- writes ----------

    public record LoginRequest(
            @NotBlank(message = "Enter a phone number or any name to continue")
            String identifier,
            String displayName,
            String role,
            String state,
            String district,
            String language) {
    }

    public record OtpRequestBody(@NotBlank(message = "Enter a phone number") String phone) {
    }

    public record OtpVerifyBody(
            @NotBlank(message = "Enter a phone number") String phone,
            String code,
            String displayName,
            String role,
            String state,
            String district) {
    }

    public record CreatePostRequest(
            @NotBlank(message = "Pick a community") String communitySlug,
            @NotBlank(message = "Pick what kind of post this is") String type,
            @NotBlank(message = "Add a title") @Size(max = 240, message = "Keep the title under 240 characters")
            String title,
            String body,
            String evidenceLevel,
            String season,
            LocalDate observedOn,
            String imageUrl,
            String mediaKind,
            String mediaPosterUrl,
            String language,
            List<String> tags) {
    }

    public record CreateCommentRequest(
            @NotBlank(message = "Write something first") String body,
            String parentCommentId,
            String signal) {
    }

    public record ConvertToCardRequest(
            @NotBlank(message = "Add a title") String title,
            @NotBlank(message = "Add a one-paragraph summary") String summary,
            String body,
            String applicableStates,
            String applicableDistricts,
            String climateNote,
            String season,
            String evidenceLevel,
            String status,
            List<String> tags,
            List<String> externalSources,
            String changeNote) {
    }

    public record UpdateCardRequest(
            String title,
            String summary,
            String body,
            String evidenceLevel,
            String status,
            String applicableStates,
            String applicableDistricts,
            String climateNote,
            String changeNote) {
    }

    public record CreateReportRequest(
            @NotBlank(message = "What is being reported?") String targetType,
            @NotBlank(message = "Missing target") String targetId,
            String targetLabel,
            @NotBlank(message = "Pick a reason") String reason,
            String details) {
    }

    public record ResolveReportRequest(
            @NotBlank(message = "Pick an outcome") String status,
            String note) {
    }

    /**
     * A question put to the answering service. Everything but the question itself is
     * optional and is filled in from the signed-in profile when left out — a farmer
     * should not have to restate their own district to ask something.
     */
    public record AskRequest(
            @NotBlank(message = "Type your question") String question,
            String state,
            String district,
            String crop,
            String sownOn,
            String language,
            Integer limit,
            Boolean generateAnswer) {
    }
}
