package com.krishicommons.domain;

import java.util.List;
import java.util.Set;

/**
 * The controlled vocabulary behind the product's structure. Post types, evidence levels,
 * community types and tag categories are fixed sets — free-text would let the knowledge
 * layer drift, which is the one thing the PRD says must not happen.
 */
public final class Vocab {

    public static final String QUESTION = "question";
    public static final String FIELD_NOTE = "field_note";
    public static final String HOW_TO = "how_to";
    public static final String EXPERIMENT = "experiment";
    public static final String LOCAL_PRACTICE = "local_practice";
    public static final String OPPORTUNITY = "opportunity";
    public static final String RESEARCH_SUMMARY = "research_summary";
    public static final String ALERT = "alert";

    public static final Set<String> POST_TYPES = Set.of(
            QUESTION, FIELD_NOTE, HOW_TO, EXPERIMENT, LOCAL_PRACTICE,
            OPPORTUNITY, RESEARCH_SUMMARY, ALERT);

    public static final String FIELD_EXPERIENCE = "field_experience";
    public static final String COMMUNITY_CONFIRMED = "community_confirmed";
    public static final String EXPERT_REVIEWED = "expert_reviewed";
    public static final String RESEARCH_BACKED = "research_backed";

    public static final Set<String> EVIDENCE_LEVELS = Set.of(
            FIELD_EXPERIENCE, COMMUNITY_CONFIRMED, EXPERT_REVIEWED, RESEARCH_BACKED);

    /**
     * The roles trusted with the knowledge layer: publishing a card, setting its evidence
     * level, and deciding a report. Everything else on the platform is open to every
     * contributor. This set exists because "expert reviewed" has to actually mean something
     * — if any signed-in account could apply that label, all four labels become decoration.
     */
    public static final Set<String> MODERATOR_ROLES = Set.of("scientist", "kvk_staff");

    public static boolean isModeratorRole(String role) {
        return role != null && MODERATOR_ROLES.contains(role);
    }

    public static final Set<String> COMMUNITY_TYPES = Set.of("domain", "geography", "crop", "profession");

    public static final Set<String> TAG_CATEGORIES = Set.of(
            "domain", "crop", "livestock", "fishery", "location", "season", "method", "language", "other");

    public static final Set<String> SEASONS = Set.of(
            "kharif", "rabi", "zaid", "perennial", "year_round", "other");

    public static final Set<String> CARD_STATUSES = Set.of("draft", "under_review", "published", "archived");

    public static final Set<String> CONTENT_STATUSES = Set.of(
            "published", "under_review", "removed", "archived", "draft");

    public static final List<String> ROLES = List.of(
            "farmer", "farm_labourer", "fisher", "aquaculture_worker", "nursery_grower",
            "home_grower", "student", "teacher", "scientist", "kvk_staff", "fpo",
            "cooperative", "ngo", "startup", "buyer", "technician", "machinery_owner", "other");

    public static final List<String> VERIFICATION_LEVELS = List.of(
            "unverified", "phone_verified", "organisation_verified", "document_verified");

    private Vocab() {
    }
}
