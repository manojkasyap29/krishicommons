package com.krishicommons.seed;

import com.krishicommons.domain.Comment;
import com.krishicommons.domain.Community;
import com.krishicommons.domain.KnowledgeCard;
import com.krishicommons.domain.KnowledgeCardRevision;
import com.krishicommons.domain.KnowledgeCardSource;
import com.krishicommons.domain.Membership;
import com.krishicommons.domain.Post;
import com.krishicommons.domain.Profile;
import com.krishicommons.domain.Report;
import com.krishicommons.domain.Tag;
import com.krishicommons.domain.Vocab;
import com.krishicommons.domain.CardTranslation;
import com.krishicommons.domain.GlossaryTerm;
import com.krishicommons.domain.Language;
import com.krishicommons.domain.Notification;
import com.krishicommons.domain.OralRecord;
import com.krishicommons.domain.Organisation;
import com.krishicommons.domain.OrganisationMember;
import com.krishicommons.domain.PostFollow;
import com.krishicommons.repo.CardTranslationRepository;
import com.krishicommons.repo.CommentRepository;
import com.krishicommons.repo.CommunityRepository;
import com.krishicommons.repo.GlossaryTermRepository;
import com.krishicommons.repo.KnowledgeCardRepository;
import com.krishicommons.repo.KnowledgeCardRevisionRepository;
import com.krishicommons.repo.KnowledgeCardSourceRepository;
import com.krishicommons.repo.LanguageRepository;
import com.krishicommons.repo.MembershipRepository;
import com.krishicommons.repo.NotificationRepository;
import com.krishicommons.repo.OralRecordRepository;
import com.krishicommons.repo.OrganisationMemberRepository;
import com.krishicommons.repo.OrganisationRepository;
import com.krishicommons.repo.PostFollowRepository;
import com.krishicommons.repo.PostRepository;
import com.krishicommons.repo.ProfileRepository;
import com.krishicommons.repo.ReportRepository;
import com.krishicommons.repo.TagRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Seeds the pilot content described in Phase 0 of the 12-week plan: a handful of real-looking
 * communities, contributors from different roles and districts, discussions across every post
 * type, and knowledge cards that were genuinely distilled from those discussions.
 *
 * It runs only when the database is empty, so restarting with H2 always gives a usable demo.
 */
@Component
public class DataSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DataSeeder.class);

    private final ProfileRepository profiles;
    private final CommunityRepository communities;
    private final TagRepository tags;
    private final PostRepository posts;
    private final CommentRepository comments;
    private final KnowledgeCardRepository cards;
    private final KnowledgeCardSourceRepository sources;
    private final KnowledgeCardRevisionRepository revisions;
    private final MembershipRepository memberships;
    private final ReportRepository reports;
    private final LanguageRepository languages;
    private final GlossaryTermRepository glossary;
    private final OrganisationRepository organisations;
    private final OrganisationMemberRepository orgMembers;
    private final CardTranslationRepository translations;
    private final NotificationRepository notifications;
    private final PostFollowRepository follows;
    private final OralRecordRepository oralRecords;

    private final Map<String, Profile> people = new HashMap<>();
    private final Map<String, Community> groups = new HashMap<>();
    private final Map<String, Tag> tagBySlug = new HashMap<>();

    public DataSeeder(ProfileRepository profiles, CommunityRepository communities,
                      TagRepository tags, PostRepository posts, CommentRepository comments,
                      KnowledgeCardRepository cards, KnowledgeCardSourceRepository sources,
                      KnowledgeCardRevisionRepository revisions, MembershipRepository memberships,
                      ReportRepository reports, LanguageRepository languages,
                      GlossaryTermRepository glossary, OrganisationRepository organisations,
                      OrganisationMemberRepository orgMembers,
                      CardTranslationRepository translations,
                      NotificationRepository notifications, PostFollowRepository follows,
                      OralRecordRepository oralRecords) {
        this.oralRecords = oralRecords;
        this.languages = languages;
        this.glossary = glossary;
        this.organisations = organisations;
        this.orgMembers = orgMembers;
        this.translations = translations;
        this.notifications = notifications;
        this.follows = follows;
        this.profiles = profiles;
        this.communities = communities;
        this.tags = tags;
        this.posts = posts;
        this.comments = comments;
        this.cards = cards;
        this.sources = sources;
        this.revisions = revisions;
        this.memberships = memberships;
        this.reports = reports;
    }

    /**
     * Seeded photography, requested at a fixed 3:2 so the feed knows its shape.
     *
     * The width parameter alone leaves the height up to whatever the original was, which
     * puts the demo in exactly the position this release set out to fix: the feed cannot
     * reserve space for an image whose proportions it does not know. Asking Unsplash to
     * crop to a known ratio means the seeded content behaves like uploaded content.
     */
    private static final int SEED_IMAGE_WIDTH = 1400;
    private static final int SEED_IMAGE_HEIGHT = 933;

    private static String img(String photoId) {
        return "https://images.unsplash.com/" + photoId
                + "?auto=format&fit=crop&w=" + SEED_IMAGE_WIDTH
                + "&h=" + SEED_IMAGE_HEIGHT + "&q=80";
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (profiles.count() > 0) {
            log.info("Data already present, skipping seed");
            return;
        }
        log.info("Seeding Krishi Commons pilot data");

        seedLanguages();
        seedTags();
        seedCommunities();
        seedPeople();
        seedPosts();
        seedKnowledge();
        seedModeration();
        seedOrganisations();
        seedGlossary();
        seedTranslations();
        seedOralArchive();
        seedFollowsAndNotifications();
        recount();

        log.info("Seeded {} contributors, {} communities, {} posts, {} knowledge cards, "
                        + "{} glossary terms, {} organisations, {} oral accounts",
                profiles.count(), communities.count(), posts.count(), cards.count(),
                glossary.count(), organisations.count(), oralRecords.count());
    }

    // ---------- vocabulary ----------

    private void seedTags() {
        tag("vegetables", "Vegetables", "domain");
        tag("flowers", "Flowers", "domain");
        tag("fisheries", "Fisheries", "domain");
        tag("dairy", "Dairy", "domain");
        tag("soil-health", "Soil health", "domain");
        tag("irrigation", "Irrigation", "domain");
        tag("home-garden", "Home garden", "domain");
        tag("machinery", "Machinery", "domain");
        tag("organic", "Organic practice", "domain");

        tag("tomato", "Tomato", "crop");
        tag("chilli", "Chilli", "crop");
        tag("okra", "Okra", "crop");
        tag("marigold", "Marigold", "crop");
        tag("rose", "Rose", "crop");
        tag("paddy", "Paddy", "crop");
        tag("ragi", "Ragi (finger millet)", "crop");
        tag("coriander", "Coriander", "crop");
        tag("spinach", "Spinach", "crop");
        tag("banana", "Banana", "crop");

        tag("crossbred-cow", "Crossbred cow", "livestock");
        tag("buffalo", "Buffalo", "livestock");
        tag("shrimp", "Shrimp", "fishery");
        tag("inland-fish", "Inland fish", "fishery");

        tag("karnataka", "Karnataka", "location");
        tag("kolar", "Kolar", "location");
        tag("bengaluru", "Bengaluru", "location");
        tag("kerala", "Kerala", "location");
        tag("alappuzha", "Alappuzha", "location");
        tag("maharashtra", "Maharashtra", "location");
        tag("kolhapur", "Kolhapur", "location");

        tag("kharif", "Kharif", "season");
        tag("rabi", "Rabi", "season");
        tag("summer", "Summer", "season");

        tag("drip-irrigation", "Drip irrigation", "method");
        tag("mulching", "Mulching", "method");
        tag("vermicompost", "Vermicompost", "method");
        tag("ipm", "Integrated pest management", "method");
        tag("raised-bed", "Raised beds", "method");
        tag("polyhouse", "Polyhouse", "method");
        tag("succession-sowing", "Succession sowing", "method");
        tag("azolla-fodder", "Azolla fodder", "method");
        tag("staking", "Staking", "method");
    }

    private void tag(String slug, String name, String category) {
        Tag saved = tags.save(new Tag(slug, name, category));
        tagBySlug.put(slug, saved);
    }

    // ---------- communities ----------

    private void seedCommunities() {
        community("field-crops", "Field crops", "domain",
                "Paddy, millets, pulses, cotton and oilseeds — sowing windows, varieties, and what actually came out of the field.",
                img("photo-1560493676-04071c5f467b"),
                "Say where and when. A yield claim without a district and a season helps nobody.");

        community("horticulture", "Horticulture", "domain",
                "Vegetables and fruit — nursery practice, spacing, staking, grading and post-harvest handling.",
                img("photo-1529313780224-1a12b68bed16"),
                "Label your evidence honestly. “Worked on my plot” is valuable; it is not a recommendation for everyone.");

        community("floriculture", "Floriculture", "domain",
                "Marigold, rose, jasmine and chrysanthemum — planting calendars, festival demand, and open-field versus polyhouse.",
                img("photo-1761847516289-146b18db765a"),
                "No brand promotion. Name an input only when you are describing what you actually used.");

        community("fisheries", "Fisheries & aquaculture", "domain",
                "Marine and inland fishing, pond and brackish-water culture, water quality, feed and fish health.",
                img("photo-1654366784694-38e023547208"),
                "Water parameters belong in the post: temperature, pH and dissolved oxygen where you measured them.");

        community("dairy-livestock", "Dairy & livestock", "domain",
                "Crossbred and indigenous cattle, buffalo, fodder planning, shed design, and animal health escalation.",
                img("photo-1573731281021-d1cc573b3310"),
                "Anything involving animal medicine must point to a veterinarian. Share observations, not prescriptions.");

        community("soil-water", "Soil, water & irrigation", "domain",
                "Soil tests in plain language, organic matter, drip and sprinkler layouts, and water budgeting.",
                img("photo-1702995878564-17fef6fa4e57"),
                "Post your soil test numbers if you have them. Interpretations without numbers get flagged for verification.");

        community("home-growing", "Home & terrace growing", "domain",
                "Balcony, terrace and backyard food growing for households — containers, potting mix, and continuous harvests.",
                img("photo-1591857177580-dc82b9ac4e1e"),
                "Be realistic about space. Do not promise a family's full vegetable needs from a small terrace.");

        community("work-machinery", "Work, machinery & training", "profession",
                "Equipment and operators, seasonal labour coordination, training, internships and field research projects.",
                img("photo-1574943320219-553eb213f72d"),
                "Opportunity posts need a location, a date window and an honest pay or cost range.");

        Community karnataka = community("karnataka", "Karnataka", "geography",
                "State-level discussion: agro-climatic zones, local varieties, markets and extension contacts.",
                img("photo-1620901433789-1d2f85a93653"),
                "Keep location at district level. Do not post exact farm coordinates.");

        Community kolar = community("kolar", "Kolar", "geography",
                "Kolar district — tomato and horticulture belt, borewell-dependent irrigation, and the local mandi.",
                img("photo-1623211269755-569fec0536d2"),
                "This is a small district community. Keep it practical and local.");
        kolar.parentSlug = karnataka.slug;
        communities.save(kolar);

        Community coastal = community("coastal-kerala", "Coastal Kerala", "geography",
                "Backwater and coastal livelihoods — inland fishing, shrimp culture, coconut and homestead farming.",
                img("photo-1666067071621-94fed3a5b0d5"),
                "Tide, season and landing-centre matter. Include them.");
        coastal.parentSlug = null;
        communities.save(coastal);
    }

    private Community community(String slug, String name, String type, String description,
                                String imageUrl, String rules) {
        Community c = new Community(slug, name, type, description, imageUrl);
        c.rules = rules;
        Community saved = communities.save(c);
        groups.put(slug, saved);
        return saved;
    }

    // ---------- people ----------

    private void seedPeople() {
        person("ramesh_kolar", "Ramesh Gowda", "farmer", "Karnataka", "Kolar",
                "Two acres of tomato and ragi near Vemagal. Been keeping written field notes since 2016.",
                "Tomato, ragi, borewell irrigation", null, 486, "organisation_verified", "kn");

        person("lakshmi_hortic", "Lakshmi Reddy", "nursery_grower", "Karnataka", "Kolar",
                "Runs a small vegetable and flower nursery. Raises seedlings for about forty growers each season.",
                "Nursery raising, grafting, marigold", "Kolar Horticulture FPO", 612,
                "organisation_verified", "kn");

        person("dr_anita_kvk", "Dr. Anita Sharma", "kvk_staff", "Karnataka", "Bengaluru Rural",
                "Horticulture scientist at the district KVK. Reviews community knowledge cards and runs field demonstrations.",
                "Plant pathology, IPM, extension", "KVK Bengaluru Rural", 934, "document_verified", "en");

        person("suresh_fisher", "Suresh Kumar", "fisher", "Kerala", "Alappuzha",
                "Inland fishing and a two-pond carp setup in the backwaters. Twenty-one years on the water.",
                "Inland fishing, carp polyculture, water quality", null, 398, "phone_verified", "ml");

        person("meena_dairy", "Meena Patil", "farmer", "Maharashtra", "Kolhapur",
                "Six crossbred cows and a half-acre fodder plot. Records milk yield and feed cost every day.",
                "Dairy management, fodder, shed design", null, 455, "organisation_verified", "mr");

        person("priya_terrace", "Priya Menon", "home_grower", "Karnataka", "Bengaluru Urban",
                "Grows most of the household's greens on an 80 sq ft terrace. Started knowing nothing in 2022.",
                "Container growing, succession sowing, compost", null, 271, "phone_verified", "en");

        person("arjun_student", "Arjun Nair", "student", "Kerala", "Thrissur",
                "Final-year agriculture student. Summarises research papers into plain language for the commons.",
                "Agronomy, research summaries", "Kerala Agricultural University", 189,
                "organisation_verified", "ml");

        person("iqbal_machinery", "Iqbal Ahmed", "machinery_owner", "Karnataka", "Kolar",
                "Owns a rotavator and a power tiller, works across eleven villages during the sowing window.",
                "Land preparation, custom hiring", null, 143, "phone_verified", "kn");

        person("kolar_fpo", "Kolar Horticulture FPO", "fpo", "Karnataka", "Kolar",
                "A 240-member producer organisation aggregating tomato, beans and flowers. Verifies member profiles.",
                "Aggregation, grading, buyer linkage", "Kolar Horticulture FPO", 520,
                "document_verified", "kn");

        person("geeta_soil", "Geeta Rao", "scientist", "Telangana", "Rangareddy",
                "Soil scientist. Translating soil health card values into practical amendment plans.",
                "Soil chemistry, organic carbon", null, 702, "document_verified", "te");

        // Everyone joins a realistic handful of communities.
        join("ramesh_kolar", "field-crops", "horticulture", "kolar", "karnataka", "soil-water");
        join("lakshmi_hortic", "horticulture", "floriculture", "kolar");
        join("dr_anita_kvk", "horticulture", "floriculture", "soil-water", "karnataka");
        join("suresh_fisher", "fisheries", "coastal-kerala");
        join("meena_dairy", "dairy-livestock", "soil-water");
        join("priya_terrace", "home-growing", "horticulture");
        join("arjun_student", "field-crops", "fisheries", "coastal-kerala");
        join("iqbal_machinery", "work-machinery", "kolar");
        join("kolar_fpo", "horticulture", "floriculture", "kolar", "work-machinery");
        join("geeta_soil", "soil-water", "field-crops");

        // Moderators for the pilot communities.
        moderator("dr_anita_kvk", "horticulture");
        moderator("dr_anita_kvk", "floriculture");
        moderator("geeta_soil", "soil-water");
        moderator("kolar_fpo", "kolar");
    }

    private void person(String handle, String name, String role, String state, String district,
                        String bio, String expertise, String org, int reputation,
                        String verification, String language) {
        Profile p = new Profile(handle, name, role, state, district);
        p.bio = bio;
        p.expertise = expertise;
        p.organisation = org;
        p.reputation = reputation;
        p.verificationLevel = verification;
        p.primaryLanguage = language;
        p.phone = "9" + String.format("%09d", Math.abs(handle.hashCode() % 1_000_000_000));
        people.put(handle, profiles.save(p));
    }

    private void join(String handle, String... slugs) {
        for (String slug : slugs) {
            Community c = groups.get(slug);
            if (c == null) continue;
            memberships.save(new Membership(people.get(handle).id, c.id, "member"));
        }
    }

    private void moderator(String handle, String slug) {
        Community c = groups.get(slug);
        memberships.findByProfileIdAndCommunityId(people.get(handle).id, c.id)
                .ifPresentOrElse(m -> {
                    m.role = "moderator";
                    memberships.save(m);
                }, () -> memberships.save(new Membership(people.get(handle).id, c.id, "moderator")));
    }

    // ---------- discussions ----------

    private final Map<String, Post> postByKey = new HashMap<>();

    private void seedPosts() {
        Post leafCurl = post("leaf-curl", Vocab.QUESTION, "ramesh_kolar", "kolar",
                "Tomato leaves curling upward three weeks after transplant — what should I check first?",
                """
                Transplanted about 1,800 tomato seedlings on 12 September in Vemagal, Kolar. Around day 20 the
                top leaves on roughly a third of the plants started curling upward and inward. The older leaves
                look normal. No obvious holes or chewing.

                What I have noticed so far:
                - The curling is worse in the two rows closest to the borewell line, which get more water.
                - There are small white flying insects under some leaves when I disturb the plant.
                - Daytime temperature has been around 33 degrees, nights much cooler.
                - Last irrigation was two days before I noticed it.

                I do not want to spray something expensive before I know what this actually is. What should I
                look at first, and what would tell me whether this is a water problem, a nutrient problem,
                or something the whiteflies are carrying?
                """,
                Vocab.FIELD_EXPERIENCE, "kharif", img("photo-1559884743-74a57598c6c7"),
                List.of("tomato", "vegetables", "kolar", "karnataka", "ipm", "kharif"),
                34, 11, LocalDate.now().minusDays(32));

        comment(leafCurl, "dr_anita_kvk", null, null,
                """
                Start by separating the two likely causes, because the action is completely different.

                Turn over the curled leaves and look along the midrib. If you find clusters of small white
                insects that fly up when disturbed, and the curling comes with slight leaf thickening and a
                leathery feel, treat it as a whitefly-transmitted viral problem — in that case no amount of
                watering correction will reverse the affected plants.

                If instead the leaves curl but stay thin and soft, and they recover somewhat in the evening,
                that is much more likely to be heat and moisture stress.

                The rows nearest the borewell curling worse actually argues against pure water stress, so look
                at the undersides carefully before you buy anything.
                """, 41);
        comment(leafCurl, "lakshmi_hortic", null, "worked_here",
                """
                I raise seedlings for this belt and I saw the same pattern in two of my customers' plots this
                season. In both cases it was whitefly pressure building up from the adjacent crop.

                One thing that genuinely helped was installing yellow sticky traps early — about 10 per acre
                at canopy height — simply so the grower could see how heavy the population was before deciding
                anything. It is cheap and it turns a guess into a count.
                """, 28);
        comment(leafCurl, "ramesh_kolar", null, null,
                """
                Checked this morning with a hand lens. There are definitely whiteflies on the undersides,
                heaviest on the border rows next to my neighbour's older crop. The curled leaves feel thick
                and slightly brittle, not soft.

                I have pulled out and burned 23 badly affected plants and put up sticky traps. Will report
                back in two weeks.
                """, 19);
        comment(leafCurl, "ramesh_kolar", null, "tried_this",
                """
                Two-week update. The traps filled up fast on the border side — roughly four times the count of
                the inner rows. Removing the worst plants early seems to have slowed the spread; new growth on
                the unaffected plants looks normal.

                Total loss is about 40 plants out of 1,800. Last year I sprayed twice on a guess and still lost
                more than this.
                """, 37);

        Post marigold = post("marigold-calendar", Vocab.FIELD_NOTE, "lakshmi_hortic", "floriculture",
                "Marigold sowing dates and what each window actually earned, three seasons running",
                """
                I raise marigold seedlings in Kolar and I have kept the dates and the mandi rates for three
                years. Sharing it because everyone asks "when should I sow for Dasara" and the honest answer
                depends on how much risk you can carry.

                What I recorded, open field, African marigold:

                - Sown mid-June, first picking from late August. Heavy rain risk at flowering. Rate was good
                  in two of three years, poor in the year it rained through the picking week.
                - Sown early July, first picking mid-September. This is the window that hit the festival
                  demand most reliably for me. Two of three years gave the best net return.
                - Sown late July, first picking early October. Safer weather, but by then everyone's crop is
                  arriving and the rate drops.

                The thing I got wrong for two years: I sowed everything in one go. Staggering across three
                dates, roughly two weeks apart, smoothed out both the labour and the price risk far more than
                picking the "perfect" date ever did.

                Spacing I settled on is 45 cm between rows and 30 cm within the row. Closer than that and
                picking becomes slow and the lower flowers stay damp.
                """,
                Vocab.FIELD_EXPERIENCE, "kharif", img("photo-1769430724125-96853e0eadbb"),
                List.of("marigold", "flowers", "kolar", "karnataka", "succession-sowing", "kharif"),
                67, 24, LocalDate.now().minusDays(58));

        comment(marigold, "dr_anita_kvk", null, null,
                """
                This matches what we see in the district demonstrations, and the staggering point is the part
                most extension material underplays.

                One addition from our trials: in the mid-June window, the loss is rarely the plant itself —
                it is the flower quality after a wet picking. If you must sow early, plan the picking so you
                are not harvesting wet flowers and holding them overnight.
                """, 22);
        comment(marigold, "kolar_fpo", null, "worked_here",
                """
                We aggregate flowers from about sixty of our members. Lakshmi's three-window pattern is close
                to what our collection records show.

                From the buyer side: the single biggest avoidable loss is flowers arriving damp and being
                graded down. Staggered sowing helps because members are not all trying to use the same drying
                space on the same morning.
                """, 18);

        Post dripNote = post("drip-spacing", Vocab.HOW_TO, "ramesh_kolar", "soil-water",
                "How I laid out drip for two acres of tomato on a limited borewell, with costs",
                """
                My borewell gives much less than it did five years ago, so in 2023 I moved the tomato block to
                drip. Writing down exactly what I did and what it cost, because the quotes I was given varied
                wildly and I had no way to judge them.

                Layout I ended up with:
                - Main line 63 mm from the sump to the block head.
                - Sub-mains 50 mm along the short side.
                - Laterals 16 mm, one per crop row, with inline drippers at 30 cm.
                - Row spacing 90 cm, plant spacing 45 cm, so one lateral serves one row.
                - A simple screen filter at the head, cleaned every third day during peak season.

                What it cost me, two acres, 2023 rates:
                - Pipes, laterals and fittings: the largest share by far.
                - Filter and valves: a small fraction of the total.
                - Labour to lay it out: three people for two days.

                What I would tell someone starting:
                1. Measure your actual water output first, at the time of day you normally irrigate. Mine was
                   about 40 percent below what I assumed.
                2. Divide the block into sections you can run one at a time. Trying to run everything at once
                   is what makes a weak borewell fail.
                3. Clean the filter on a schedule, not when you notice a problem. Every blocked dripper I had
                   in the first season traced back to a filter I had left too long.
                4. Mulch after the drip is laid, not before, or you will be lifting it again.

                Second season result: same block, visibly less water used, and I could finish irrigating in
                sections instead of waiting on the well to recover.
                """,
                Vocab.FIELD_EXPERIENCE, "rabi", img("photo-1560493676-04071c5f467b"),
                List.of("drip-irrigation", "irrigation", "tomato", "kolar", "mulching", "soil-health"),
                82, 31, LocalDate.now().minusDays(74));

        comment(dripNote, "geeta_soil", null, null,
                """
                The sectioning advice is the most important line here and it generalises well beyond Kolar.

                I would add one measurement: check the pressure at the far end of your longest lateral, not
                just at the head. Most "uneven growth" complaints I am asked about turn out to be a pressure
                drop at the tail end rather than anything in the soil.
                """, 29);
        comment(dripNote, "iqbal_machinery", null, null,
                """
                If you are laying drip after deep ploughing, get the land levelled properly first. I have been
                called back to re-work blocks where the laterals sat in dips and held water at a few points.
                Half a day of levelling saves a season of uneven rows.
                """, 12);

        Post pondOxygen = post("pond-oxygen", Vocab.QUESTION, "suresh_fisher", "fisheries",
                "Fish gasping at the surface at dawn in my carp pond — what do I measure before changing anything?",
                """
                I have two ponds in the Alappuzha backwaters, mixed carp. For the last five mornings the fish
                in the smaller pond come to the surface around first light and gulp at the air. By mid-morning
                they are normal again.

                Conditions:
                - Pond is about 0.3 hectare, roughly 1.4 m deep.
                - The water has turned noticeably green over the past three weeks.
                - Heavy feeding — I increased the feed when the fish started growing well.
                - Hot days, very still nights, no wind at all.
                - No dead fish so far.

                I have been told to add lime, and also been told to stop feeding. I do not want to do both
                blindly. What should I actually measure first, and at what time of day?
                """,
                Vocab.FIELD_EXPERIENCE, "summer", img("photo-1569776266909-59a73e89f231"),
                List.of("inland-fish", "fisheries", "alappuzha", "kerala", "summer"),
                45, 16, LocalDate.now().minusDays(21));

        comment(pondOxygen, "arjun_student", null, null,
                """
                The timing is the clue worth following: dawn is when dissolved oxygen is at its lowest, because
                the algae that produced oxygen all day have been consuming it all night.

                Measure dissolved oxygen just before sunrise, not in the afternoon — an afternoon reading on a
                green pond can look perfectly fine and tell you nothing about the problem. Take it at about
                30 cm below the surface and again near the bottom if you can.

                A dense green bloom plus heavy feeding plus still, hot nights is the classic combination behind
                exactly this pattern.
                """, 33);
        comment(pondOxygen, "suresh_fisher", null, "tried_this",
                """
                Borrowed a meter from the fisheries office and measured at 5:30 am for three days. The readings
                before sunrise were far lower than anything I measured in the afternoon — I had been checking
                at the wrong time of day for years.

                I cut the feed back for a week and started running water in for a couple of hours at night.
                The dawn gasping stopped by the fourth morning. No losses.
                """, 27);

        Post azolla = post("azolla", Vocab.EXPERIMENT, "meena_dairy", "dairy-livestock",
                "Side-by-side trial: azolla as part of the feed for three of my six cows, 90 days",
                """
                I keep daily milk and feed records, so I ran this as a proper comparison rather than a feeling.

                Setup:
                - Six crossbred cows, all in mid-lactation, similar body condition.
                - Three cows got azolla as a partial replacement for a portion of the concentrate.
                - Three cows continued on the usual ration.
                - 90 days, same shed, same milking routine, same person milking.
                - Azolla grown in two shallow beds behind the shed.

                What I measured: daily milk yield per cow, concentrate used, and the time I spent on the
                azolla beds.

                What I found:
                - Milk yield in the azolla group held steady while I reduced concentrate somewhat. It did not
                  jump up, which is what some videos had led me to expect.
                - The real saving was in concentrate purchased, not in extra milk.
                - The cost nobody mentions is labour. The beds need attention almost daily in hot weather or
                  they crash, and twice they did.

                Honest conclusion: worth it for me because the beds are ten steps from the shed and I was
                already there twice a day. I would not recommend it to someone who would need to travel to
                tend the beds.
                """,
                Vocab.FIELD_EXPERIENCE, "year_round", img("photo-1641939193329-7071068dc40f"),
                List.of("azolla-fodder", "dairy", "crossbred-cow", "kolhapur", "maharashtra"),
                58, 19, LocalDate.now().minusDays(44));

        comment(azolla, "dr_anita_kvk", null, null,
                """
                Thank you for reporting a modest result honestly — this is far more useful than the claims that
                circulate about azolla.

                Your framing is right: treat it as a partial concentrate replacement with a labour cost, not as
                a yield booster. The two bed crashes are also worth keeping in the write-up; anyone planning
                this should budget for that happening.
                """, 31);
        comment(azolla, "arjun_student", null, "needs_verification",
                """
                One thing that would strengthen this if you run it again: note the ambient temperature when the
                beds crashed. Most of the failures reported in the literature cluster above a fairly specific
                temperature band, and a local number for Kolhapur would be genuinely useful to the next person.
                """, 14);

        Post terrace = post("terrace-greens", Vocab.HOW_TO, "priya_terrace", "home-growing",
                "Two years of an 80 sq ft terrace: what actually feeds a family of four, and what does not",
                """
                I started in 2022 knowing nothing. Writing down what worked so the next person skips my first-year
                mistakes.

                What the space is: 80 sq ft of usable terrace in Bengaluru, roughly 5 hours of direct sun,
                tap water, 18 grow bags and 4 shallow troughs.

                What genuinely contributes to our cooking:
                - Coriander, sown in a fresh trough every two weeks. This is the single highest-value thing
                  I grow. We never buy it now.
                - Spinach and amaranth in succession, cut-and-come-again. Reliable greens most weeks.
                - Chilli — two plants have supplied us for over a year with almost no attention.
                - Curry leaf — one pot, slow to establish, then permanent.

                What looks good in photos and does not feed you:
                - Tomato. Four bags gave us maybe three weeks of tomatoes and needed staking, more sun than I
                  have, and constant watching. I still grow one for the pleasure of it, not for the kitchen.
                - Anything that needs 6+ hours of sun if you do not actually have 6+ hours.

                The three things that changed my results:
                1. Sowing a small amount every two weeks instead of everything at once. My first year gave one
                   big harvest and then nothing for months.
                2. Potting mix depth. Leafy greens did badly in shallow trays and fine once I gave them 20 cm.
                3. Accepting what the space can do. An 80 sq ft terrace can supply a family's herbs and a good
                   share of its greens. It cannot supply staples, and believing it could is why I nearly quit.
                """,
                Vocab.FIELD_EXPERIENCE, "year_round", img("photo-1591857177580-dc82b9ac4e1e"),
                List.of("home-garden", "coriander", "spinach", "bengaluru", "succession-sowing", "raised-bed"),
                94, 27, LocalDate.now().minusDays(63));

        comment(terrace, "lakshmi_hortic", null, "worked_here",
                """
                The honesty about tomato is refreshing. I sell seedlings and people ask for tomato almost every
                time, then come back disappointed because their balcony gets three hours of sun.

                I now ask one question before selling: where does the sun fall at 11 am and at 3 pm? If the
                answer is "it does not", I steer them to greens and chilli.
                """, 26);
        comment(terrace, "priya_terrace", null, null,
                """
                That question is better than anything I worked out myself in year one. Adding it to how I explain
                this to neighbours.
                """, 9);

        Post soilCard = post("soil-card", Vocab.RESEARCH_SUMMARY, "geeta_soil", "soil-water",
                "Reading your soil health card: what the numbers mean before anyone sells you an amendment",
                """
                Plain-language summary of how to read the common values on a soil health card, written because
                most growers I meet have the card and have never had it explained.

                Organic carbon
                This is the single most useful number on the card. It tells you how much the soil can hold on to
                water and nutrients. Low organic carbon is the reason fertiliser applied at the right rate still
                does not seem to work. The fix is slow and biological — compost, residue, cover — not a bag.

                pH
                Affects whether nutrients already present can be taken up at all. Correcting pH can "release"
                nutrients the soil already holds. This is why a nutrient deficiency symptom does not always mean
                a nutrient shortage.

                Nitrogen, phosphorus, potassium
                These are the numbers people jump to first, and they are the least stable — nitrogen in
                particular changes through the season. Treat them as a direction, not a prescription.

                Micronutrients
                Usually only worth acting on when a reading is low and you are also seeing a matching symptom in
                the field. Acting on a number alone is how people end up applying things they did not need.

                How I would use the card
                1. Read organic carbon first and plan for it over seasons, not weeks.
                2. Check pH second, because it changes what everything else means.
                3. Use N, P, K as a direction for this season's plan.
                4. Act on micronutrients only with a matching field symptom.

                What the card cannot tell you: anything about your field's variation. One sample from a varied
                field averages away the problem patch.
                """,
                Vocab.RESEARCH_BACKED, "year_round", img("photo-1615829254885-d4bfd5ce700e"),
                List.of("soil-health", "organic", "vermicompost"),
                71, 22, LocalDate.now().minusDays(38));

        comment(soilCard, "ramesh_kolar", null, null,
                """
                The point about one sample averaging away the problem patch explains something that confused me
                for years. The wet corner of my block has always behaved differently and the card never showed it.
                """, 17);

        post("rotavator", Vocab.OPPORTUNITY, "iqbal_machinery", "work-machinery",
                "Rotavator and power tiller available across eleven villages near Vemagal, November window",
                """
                Land preparation available for the November sowing window around Vemagal, Srinivaspur road side.

                What I have: a rotavator and a power tiller, and I operate both myself.
                Area I cover: eleven villages, roughly within 20 km.
                Dates: available from 3 November, filling up from the second week.
                Rate: charged per hour, varies with plot condition — I will quote after seeing the plot, and I
                will tell you honestly if your plot does not need a second pass.

                Please message here rather than asking for my number in the comments. I will share contact once
                we have agreed dates, as the community rules suggest.
                """,
                Vocab.FIELD_EXPERIENCE, "rabi", img("photo-1574943320219-553eb213f72d"),
                List.of("machinery", "kolar", "karnataka", "rabi"),
                23, 7, LocalDate.now().minusDays(9));

        Post ragi = post("ragi-practice", Vocab.LOCAL_PRACTICE, "ramesh_kolar", "field-crops",
                "The old ragi–field bean mix my grandfather used, and why I came back to it",
                """
                Recording this because the people who know it are getting old and nobody has written it down for
                this part of Kolar.

                The practice: ragi sown with field bean scattered through it, not as a separate block. Perhaps
                one part bean to a much larger part ragi, broadcast together. Nobody measured it; it was done by
                hand and by eye.

                Why it was done, as it was explained to me:
                - The bean climbs the ragi and needs no separate support.
                - Something about the bean helps the soil for the following crop. My grandfather said the land
                  "rests better" after it.
                - If the rain failed, you still ate. Two crops failing completely is rarer than one.
                - The bean came in after the ragi, so the harvest was spread out.

                Why I stopped: I moved to sole ragi for about eight years because it was easier to manage and
                easier to sell.

                Why I came back in 2022: two consecutive years of poor rainfall. The mixed plot gave me less
                ragi but it gave me something, and the household ate from it.

                What I would want verified: I am describing a practice and a household outcome, not a measured
                trial. The soil claim in particular is what I was told, not what I have measured.
                """,
                Vocab.FIELD_EXPERIENCE, "kharif", img("photo-1530507629858-e4977d30e9e0"),
                List.of("ragi", "kolar", "karnataka", "organic", "kharif", "soil-health"),
                88, 26, LocalDate.now().minusDays(52));

        comment(ragi, "dr_anita_kvk", null, null,
                """
                This is exactly the kind of post the knowledge layer exists for, and I want to be careful about
                how we label it.

                The risk-spreading and the staggered harvest are well supported. The "land rests better" part
                has a plausible mechanism behind it, but what Ramesh has given us is inherited explanation plus
                household outcome — not measurement.

                I would publish this as a local practice with the soil claim marked as reported rather than
                established. That keeps the knowledge without overstating it.
                """, 44);
        comment(ragi, "arjun_student", null, null,
                """
                Happy to pull together what the published work says on cereal–legume intercropping for this
                agro-climatic zone and add it as a source, so the card can separate the inherited explanation
                from the measured part.
                """, 21);
        comment(ragi, "geeta_soil", null, "needs_verification",
                """
                Supporting Anita's framing. If anyone in this community still grows the mix and would sample
                organic carbon in a mixed plot and an adjacent sole-ragi plot, that would move the soil claim
                from reported to measured. That is a genuinely open question worth recording.
                """, 25);

        post("whitefly-alert", Vocab.ALERT, "kolar_fpo", "kolar",
                "Rising whitefly counts reported by members across the Vemagal–Srinivaspur side",
                """
                Collating what our members are reporting so growers in the belt can check their own plots early
                rather than find out late.

                What we are hearing: eleven members across the Vemagal and Srinivaspur side have reported
                noticeably higher whitefly counts on tomato over the past two weeks, mostly on plots adjacent to
                older standing crop.

                What this is: an aggregation of member reports and sticky-trap counts they shared with us. It is
                not a survey and not an official advisory.

                What we are suggesting members do:
                - Check leaf undersides on border rows first, since that is where counts are highest.
                - Put up sticky traps to get a count before deciding anything.
                - Remove and destroy badly affected plants early rather than waiting.
                - Talk to the KVK before any spray decision, especially if your crop is near picking.

                We will update this post as more members report.
                """,
                Vocab.COMMUNITY_CONFIRMED, "kharif", img("photo-1694011772133-dc4b3ff3f24f"),
                List.of("tomato", "ipm", "kolar", "karnataka", "vegetables"),
                52, 13, LocalDate.now().minusDays(6));

        post("shrimp-question", Vocab.QUESTION, "suresh_fisher", "coastal-kerala",
                "First brackish-water shrimp pond: what should I record from day one?",
                """
                I am preparing a small brackish-water pond for shrimp for the first time next season, alongside
                the carp ponds I already run.

                I know from the carp ponds that the thing I regret is not having written anything down in the
                first year. So before I start: what should I be recording from day one, and how often?

                I would rather set up a simple notebook habit I can actually keep than an elaborate system I
                abandon by month two.
                """,
                Vocab.FIELD_EXPERIENCE, "summer", img("photo-1532189780823-eb6806b895c9"),
                List.of("shrimp", "fisheries", "alappuzha", "kerala"),
                19, 4, LocalDate.now().minusDays(3));

        post("banana-wind", Vocab.FIELD_NOTE, "arjun_student", "horticulture",
                "What the wind did to an unpropped banana block, and what the propped rows showed",
                """
                Field observation from a university block, recorded because the contrast was unusually clean.

                A squall came through in the third week of the bunch-filling stage. Part of the block had been
                propped with bamboo as a routine practice; an adjacent part had not yet been done.

                What I observed afterwards:
                - The unpropped section had substantially more plants down, and the losses were concentrated in
                  plants carrying the heaviest bunches.
                - In the propped section the damage was mostly torn leaves rather than toppled plants.
                - Plants on the windward edge were worse off in both sections.

                This is a single event in one block, so I would not put a number on it. But the pattern — heavy
                bunch plus no prop plus edge position — was consistent enough to be worth writing down.
                """,
                Vocab.FIELD_EXPERIENCE, "kharif", img("photo-1683506684881-efbb5203eacf"),
                List.of("banana", "horticulture", "kerala", "staking"),
                31, 8, LocalDate.now().minusDays(15));

        postByKey.put("leaf-curl", leafCurl);
        postByKey.put("marigold-calendar", marigold);
        postByKey.put("drip-spacing", dripNote);
        postByKey.put("pond-oxygen", pondOxygen);
        postByKey.put("azolla", azolla);
        postByKey.put("terrace-greens", terrace);
        postByKey.put("soil-card", soilCard);
        postByKey.put("ragi-practice", ragi);
    }

    private Post post(String key, String type, String authorHandle, String communitySlug,
                      String title, String body, String evidence, String season, String imageUrl,
                      List<String> tagSlugs, int upvotes, int views, LocalDate observedOn) {
        Post p = new Post();
        p.author = people.get(authorHandle);
        p.community = groups.get(communitySlug);
        p.type = type;
        p.title = title;
        p.body = body.strip();
        p.evidenceLevel = evidence;
        p.season = season;
        p.imageUrl = imageUrl;
        if (imageUrl != null) {
            p.imageWidth = SEED_IMAGE_WIDTH;
            p.imageHeight = SEED_IMAGE_HEIGHT;
            // Unsplash resizes on request, so the "thumbnail" is the same photograph
            // asked for small. Uploaded images use the 480px file the worker writes.
            p.thumbUrl = imageUrl.replace("w=" + SEED_IMAGE_WIDTH, "w=48")
                                 .replace("h=" + SEED_IMAGE_HEIGHT, "h=32")
                                 .replace("q=80", "q=40&blur=12");
        }
        p.upvotes = upvotes;
        p.viewCount = views * 7 + 19;
        p.observedOn = observedOn;
        p.language = "en";

        Set<Tag> resolved = new LinkedHashSet<>();
        for (String slug : tagSlugs) {
            Tag t = tagBySlug.get(slug);
            if (t == null) continue;
            t.useCount = t.useCount + 1;
            tags.save(t);
            resolved.add(t);
        }
        p.tags = resolved;

        long daysAgo = ChronoUnit.DAYS.between(observedOn, LocalDate.now());
        p.createdAt = Instant.now().minus(Math.max(1, daysAgo), ChronoUnit.DAYS);
        p.updatedAt = p.createdAt;

        Post saved = posts.save(p);
        postByKey.put(key, saved);
        return saved;
    }

    private void comment(Post post, String authorHandle, String parentId, String signal,
                         String body, int upvotes) {
        Comment c = new Comment();
        c.post = post;
        c.author = people.get(authorHandle);
        c.parentCommentId = parentId;
        c.signal = signal;
        c.body = body.strip();
        c.upvotes = upvotes;
        c.createdAt = post.createdAt.plus(1 + comments.count() % 5, ChronoUnit.DAYS);
        comments.save(c);
    }

    // ---------- knowledge layer ----------

    private void seedKnowledge() {
        card("Upward leaf curl in transplanted tomato: how to tell a whitefly-borne problem from heat stress",
                """
                Upward curling of the youngest tomato leaves 2–4 weeks after transplant has two common and very
                different causes. Leaves that curl and also thicken, feel leathery, and do not recover overnight,
                together with whiteflies on the leaf undersides, point to a whitefly-transmitted viral problem —
                affected plants will not recover. Leaves that stay thin and soft and partly recover in the evening
                point to heat and moisture stress instead. Check leaf undersides with a hand lens and count
                whiteflies on sticky traps before buying any input.
                """,
                """
                ## What to check, in order

                1. **Turn over the youngest curled leaves** and look along the midrib with a hand lens. Note
                   whether small white insects fly up when the plant is disturbed.
                2. **Feel the curled leaf.** Thickened, leathery and brittle suggests a viral problem. Thin and
                   soft suggests stress.
                3. **Check again in the evening.** Stress-related curling partly relaxes once the day cools;
                   virus-related curling does not.
                4. **Put up yellow sticky traps** at canopy height — around 10 per acre — to turn an impression
                   into a count before deciding anything.
                5. **Look at where it is worst.** Heaviest curling on rows adjacent to older standing crop points
                   to incoming whitefly pressure rather than irrigation.

                ## Reported outcomes

                In the Kolar field report behind this card, border rows next to an older crop carried roughly four
                times the trap count of inner rows. Removing the worst-affected plants early limited the total
                loss to about 40 plants out of 1,800 — a smaller loss than the same grower had in a previous
                season after spraying twice on a guess.

                ## What this card does not say

                It does not name a chemical and it does not confirm a specific virus. Confirming the pathogen and
                deciding on any spray — especially near picking — is a conversation for your KVK or a plant
                protection officer.

                ## Where it applies

                Reported from the Kolar tomato belt in Karnataka during kharif, on transplanted tomato under
                borewell irrigation. The diagnostic steps generalise; the pest pressure and timing do not.
                """,
                "published", Vocab.EXPERT_REVIEWED, "Karnataka", "Kolar",
                "Semi-arid, borewell irrigated; daytime around 33 °C with cooler nights at the time of the report.",
                "kharif", img("photo-1559884743-74a57598c6c7"),
                "leaf-curl", "dr_anita_kvk", "ramesh_kolar",
                List.of("tomato", "vegetables", "ipm", "kolar", "karnataka"),
                List.of(), 412,
                List.of(
                        rev(1, "Created from the Kolar leaf-curl discussion, covering the two-cause split and the hand-lens check.", "ramesh_kolar"),
                        rev(2, "Added the sticky-trap count step and the border-row observation after the grower's two-week update.", "lakshmi_hortic"),
                        rev(3, "Reviewed. Tightened the diagnostic order, added the evening re-check, and made explicit that no chemical is recommended here.", "dr_anita_kvk")));

        card("Staggered marigold sowing for festival demand in the Kolar belt",
                """
                Across three recorded seasons of open-field African marigold in Kolar, sowing in a single window
                exposed the whole crop to one weather and one price outcome. Splitting the sowing across roughly
                three dates about two weeks apart — spanning mid-June to late July — smoothed both labour and
                price risk more reliably than trying to identify the single best date. The early window carried
                rain risk at flowering; the late window met a crowded market.
                """,
                """
                ## The three windows, as recorded

                | Sowing | First picking | Main risk |
                |---|---|---|
                | Mid-June | Late August | Heavy rain during flowering and picking |
                | Early July | Mid-September | Balanced; met festival demand most reliably |
                | Late July | Early October | Safer weather, but crowded market and lower rate |

                ## What the contributor changed

                Sowing everything on one date for two seasons produced a single concentrated picking and a single
                price exposure. Staggering across three dates spread the labour requirement and reduced the
                consequence of any one bad week.

                ## Spacing

                Settled at 45 cm between rows and 30 cm within the row. Closer spacing slowed picking and left
                lower flowers damp.

                ## Post-harvest note from the aggregator

                The FPO collecting from around sixty members reports that the largest avoidable loss is flowers
                arriving damp and being graded down. Staggered sowing helps indirectly, because members are not
                all competing for the same drying space on the same morning.

                ## Where it applies

                Open-field African marigold, Kolar district, Karnataka, kharif. Festival timing is specific to
                the Dasara demand peak — the staggering principle travels, the dates do not.
                """,
                "published", Vocab.COMMUNITY_CONFIRMED, "Karnataka", "Kolar",
                "Semi-arid open field; rain risk concentrated in the August picking window.",
                "kharif", img("photo-1761847516289-146b18db765a"),
                "marigold-calendar", "dr_anita_kvk", "lakshmi_hortic",
                List.of("marigold", "flowers", "succession-sowing", "kolar", "karnataka"),
                List.of(), 338,
                List.of(
                        rev(1, "Created from three seasons of recorded sowing dates and mandi outcomes.", "lakshmi_hortic"),
                        rev(2, "Added the FPO's post-harvest grading observation and the wet-picking caution.", "kolar_fpo"),
                        rev(3, "Reviewed. Marked the dates as district-specific and separated the transferable principle from the local calendar.", "dr_anita_kvk")));

        card("Dawn oxygen crash in green inland ponds: measure before sunrise, not in the afternoon",
                """
                Fish gulping at the surface at first light and behaving normally by mid-morning is the signature of
                an overnight dissolved-oxygen crash, not a disease. A dense green bloom, heavy feeding, and still
                hot nights together drive it: the algae producing oxygen all day consume it all night. Dissolved
                oxygen must be measured just before sunrise — an afternoon reading on the same pond can look
                entirely normal and hide the problem.
                """,
                """
                ## Why the timing of the measurement decides everything

                Dissolved oxygen in a bloom-heavy pond swings widely across the day. It peaks in the afternoon
                when photosynthesis is strongest and bottoms out just before dawn after a full night of
                respiration. Measuring in the afternoon is the single most common reason this problem is missed.

                ## What to measure, and when

                - **Dissolved oxygen just before sunrise**, about 30 cm below the surface, and near the bottom if
                  your equipment allows.
                - Repeat for **three consecutive mornings** before concluding anything.
                - Note **water colour**, **recent feed rate**, and whether nights have been **still and hot**.

                ## The combination to watch for

                Dense green water, recently increased feeding, shallow pond, and windless hot nights. In the
                reported case the pond was about 0.3 ha at roughly 1.4 m depth, had turned noticeably green over
                three weeks, and feeding had been increased as the fish grew well.

                ## Reported outcome

                After measuring before dawn, the contributor reduced feed for a week and ran fresh water in for a
                couple of hours at night. Dawn gasping stopped by the fourth morning with no mortality.

                ## What this card does not say

                It does not recommend liming as a response to this pattern — that advice was offered to the
                contributor and was not what resolved it. Treatments that change water chemistry should follow a
                measurement, not substitute for one.

                ## Where it applies

                Inland mixed-carp ponds in the Alappuzha backwaters, Kerala, in hot still weather. The dawn-versus-
                afternoon measurement principle applies to green ponds generally.
                """,
                "published", Vocab.EXPERT_REVIEWED, "Kerala", "Alappuzha",
                "Backwater inland ponds, roughly 1.4 m deep; hot days and windless nights at the time of the report.",
                "summer", img("photo-1569776266909-59a73e89f231"),
                "pond-oxygen", "arjun_student", "suresh_fisher",
                List.of("inland-fish", "fisheries", "alappuzha", "kerala"),
                List.of(), 286,
                List.of(
                        rev(1, "Created from the Alappuzha dawn-gasping discussion.", "suresh_fisher"),
                        rev(2, "Reviewed and restructured around the measurement-timing point; added the three-morning protocol and the note on liming.", "arjun_student")));

        card("What an 80 sq ft terrace can actually supply a household — and what it cannot",
                """
                Two years of records from an 80 sq ft Bengaluru terrace with about five hours of direct sun: herbs
                and leafy greens can genuinely replace regular purchases, while fruiting crops like tomato
                contribute far less than their popularity suggests. Sowing a small amount every two weeks, rather
                than everything at once, is what turns a single harvest into continuous supply. Setting honest
                expectations about staples is part of the advice, not a caveat to it.
                """,
                """
                ## What reliably contributed

                - **Coriander** — a fresh trough sown every two weeks. The highest-value crop in the space;
                  replaced purchases entirely.
                - **Spinach and amaranth** — cut-and-come-again in succession, giving greens most weeks.
                - **Chilli** — two plants supplied the household for over a year with minimal attention.
                - **Curry leaf** — one pot, slow to establish, then effectively permanent.

                ## What under-delivered

                - **Tomato** — four grow bags yielded roughly three weeks of fruit while needing staking, more sun
                  than the terrace received, and constant attention.
                - **Anything needing 6+ hours of sun** on a terrace that does not get it.

                ## The three changes that mattered

                1. **Succession sowing.** Sowing everything at once gave one large harvest then months of nothing.
                2. **Potting depth.** Leafy greens failed in shallow trays and performed once given about 20 cm.
                3. **Matching expectations to the space.** Herbs and a good share of greens are achievable;
                   staples are not.

                ## A screening question before you buy seedlings

                From a nursery grower in this discussion: *where does the sun fall at 11 am and at 3 pm?* If the
                answer is "it does not", greens and chilli are the honest recommendation over tomato.

                ## Where it applies

                Urban terrace, Bengaluru, roughly five hours of direct sun, tap water, container growing,
                year-round. Sun hours and container depth transfer; the crop list reflects a Bengaluru climate.
                """,
                "published", Vocab.COMMUNITY_CONFIRMED, "Karnataka", "Bengaluru Urban",
                "Urban terrace, about five hours direct sun, container growing with tap water.",
                "year_round", img("photo-1591857177580-dc82b9ac4e1e"),
                "terrace-greens", "lakshmi_hortic", "priya_terrace",
                List.of("home-garden", "coriander", "spinach", "succession-sowing", "bengaluru"),
                List.of(), 503,
                List.of(
                        rev(1, "Created from two years of terrace records.", "priya_terrace"),
                        rev(2, "Added the nursery grower's sun-hours screening question and sharpened the expectation-setting section.", "lakshmi_hortic")));

        // One card deliberately left mid-review, so the moderation queue has real work in it.
        card("Ragi intercropped with field bean in Kolar: recorded practice, with the soil claim unverified",
                """
                An inherited Kolar practice of broadcasting field bean through a ragi crop rather than growing it
                as a separate block. The risk-spreading and staggered-harvest benefits are consistently reported
                and plausible. The accompanying claim that the land "rests better" for the following crop is
                recorded here as inherited explanation and household observation — it has not been measured, and
                is explicitly flagged as an open question.
                """,
                """
                ## The practice as described

                Field bean broadcast together with ragi — roughly one part bean to a much larger part ragi, sown
                by hand and judged by eye rather than measured. The bean climbs the ragi and needs no separate
                support.

                ## Reported benefits

                - **Risk spreading.** Two crops failing completely is rarer than one. In two consecutive poor-
                  rainfall years the mixed plot yielded less ragi but still fed the household.
                - **Staggered harvest.** The bean comes in after the ragi, spreading labour and food availability.
                - **No separate support needed** for the bean.

                ## The unverified claim

                The contributor was told, and repeats, that the land "rests better" after the mix. Cereal–legume
                intercropping does have a plausible mechanism behind this, but what is recorded here is inherited
                explanation plus household outcome — not measurement from these plots.

                ## Open question this card is asking

                Paired organic-carbon sampling from a mixed plot and an adjacent sole-ragi plot in the same
                locality would move the soil claim from reported to measured. If you grow this mix in Kolar and
                would sample both, that result belongs in this card.

                ## Status

                Held at under review until either a published source for this agro-climatic zone or local
                measurement is attached. It is published as a record of practice, not as a recommendation.
                """,
                "under_review", Vocab.FIELD_EXPERIENCE, "Karnataka", "Kolar",
                "Rainfed semi-arid Kolar; recorded across years including two consecutive poor-rainfall seasons.",
                "kharif", img("photo-1530507629858-e4977d30e9e0"),
                "ragi-practice", null, "ramesh_kolar",
                List.of("ragi", "organic", "soil-health", "kolar", "karnataka"),
                List.of(), 97,
                List.of(
                        rev(1, "Recorded the practice as described, with the soil claim kept separate from the reported outcomes.", "ramesh_kolar"),
                        rev(2, "Flagged the soil claim as unverified and added the paired-sampling open question. Holding at under review.", "geeta_soil")));
    }

    private record Rev(int version, String note, String editor) {
    }

    private Rev rev(int version, String note, String editor) {
        return new Rev(version, note, editor);
    }

    private void card(String title, String summary, String body, String status, String evidence,
                      String states, String districts, String climate, String season,
                      String imageUrl, String originKey, String reviewerHandle,
                      String creatorHandle, List<String> tagSlugs, List<String> externalUrls,
                      int views, List<Rev> revs) {
        KnowledgeCard c = new KnowledgeCard();
        c.title = title;
        c.summary = summary.strip().replaceAll("\\s*\\n\\s*", " ");
        c.body = body.strip();
        c.status = status;
        c.evidenceLevel = evidence;
        c.applicableStates = states;
        c.applicableDistricts = districts;
        c.climateNote = climate;
        c.season = season;
        c.imageUrl = imageUrl;
        c.viewCount = views;
        c.createdBy = people.get(creatorHandle);
        c.version = revs.size();

        Post origin = postByKey.get(originKey);
        if (origin != null) c.originPostId = origin.id;

        if (reviewerHandle != null) {
            c.reviewedBy = people.get(reviewerHandle);
            c.lastReviewedAt = Instant.now().minus(4, ChronoUnit.DAYS);
        }

        Set<Tag> resolved = new LinkedHashSet<>();
        for (String slug : tagSlugs) {
            Tag t = tagBySlug.get(slug);
            if (t != null) resolved.add(t);
        }
        c.tags = resolved;
        c.createdAt = origin == null ? Instant.now().minus(20, ChronoUnit.DAYS)
                : origin.createdAt.plus(6, ChronoUnit.DAYS);
        c.updatedAt = Instant.now().minus(3, ChronoUnit.DAYS);

        KnowledgeCard saved = cards.save(c);

        if (origin != null) {
            sources.save(new KnowledgeCardSource(saved.id, "internal_post", origin.id, null,
                    "Field discussion: " + origin.title));
            origin.knowledgeCardId = saved.id;
            posts.save(origin);
        }
        for (String url : externalUrls) {
            sources.save(new KnowledgeCardSource(saved.id, "external_url", null, url,
                    "External reference"));
        }

        List<KnowledgeCardRevision> list = new ArrayList<>();
        for (Rev r : revs) {
            KnowledgeCardRevision rv = new KnowledgeCardRevision(saved.id, r.version(), saved.title,
                    saved.summary, saved.body, people.get(r.editor()).handle, r.note());
            rv.createdAt = saved.createdAt.plus(r.version() * 2L, ChronoUnit.DAYS);
            list.add(rv);
        }
        revisions.saveAll(list);
    }

    // ---------- moderation queue ----------

    private void seedModeration() {
        report("spam_or_promotion", "post", postByKey.get("marigold-calendar"),
                "arjun_student",
                "A reply on this thread was pushing a specific branded product with a dealer phone number. "
                        + "Flagging per the no-hidden-promotion rule rather than arguing in the thread.");

        report("misinformation", "post", postByKey.get("azolla"), "priya_terrace",
                "Someone shared this experiment elsewhere claiming azolla doubles milk yield, which is the "
                        + "opposite of what the post actually reports. Worth a moderator note on the thread.");

        Report resolved = report("off_topic", "post", postByKey.get("rotavator"), "ramesh_kolar",
                "Comments on this opportunity post had turned into an unrelated argument about mandi rates.");
        resolved.status = "actioned";
        resolved.resolvedBy = "kolar_fpo";
        resolved.resolutionNote = "Off-topic replies removed; the opportunity post itself is fine and stays up.";
        resolved.resolvedAt = Instant.now().minus(2, ChronoUnit.DAYS);
        reports.save(resolved);
    }

    private Report report(String reason, String targetType, Post target, String reporter,
                          String details) {
        Report r = new Report();
        r.reason = reason;
        r.targetType = targetType;
        r.targetId = target == null ? "unknown" : target.id;
        r.targetLabel = target == null ? "unknown" : target.title;
        r.reporterHandle = people.get(reporter).handle;
        r.details = details;
        r.createdAt = Instant.now().minus(3, ChronoUnit.DAYS);
        return reports.save(r);
    }

    // ---------- languages ----------

    private void seedLanguages() {
        languages.save(new Language("en", "English", "English", 1));
        languages.save(new Language("hi", "Hindi", "हिन्दी", 2));
        languages.save(new Language("kn", "Kannada", "ಕನ್ನಡ", 3));
        languages.save(new Language("ml", "Malayalam", "മലയാളം", 4));
        languages.save(new Language("mr", "Marathi", "मराठी", 5));
        languages.save(new Language("ta", "Tamil", "தமிழ்", 6));
        languages.save(new Language("te", "Telugu", "తెలుగు", 7));
    }

    // ---------- organisations ----------

    private final Map<String, Organisation> orgs = new HashMap<>();

    private void seedOrganisations() {
        Organisation fpo = org("kolar-horticulture-fpo", "Kolar Horticulture FPO", "fpo",
                """
                A 240-member farmer producer organisation aggregating tomato, beans and flowers
                across the Vemagal and Srinivaspur side of Kolar district. Runs a collection
                point, grades produce, and connects members to buyers in Bengaluru.
                """,
                "Karnataka", "Kolar", img("photo-1623211269755-569fec0536d2"), true,
                """
                We confirm that a member actually farms in this district and has delivered
                produce through our collection point. We do not vouch for anyone's agronomic
                claims, and we do not verify land ownership.
                """);

        Organisation kvk = org("kvk-bengaluru-rural", "KVK Bengaluru Rural", "kvk",
                """
                District Krishi Vigyan Kendra. Runs field demonstrations, soil testing and
                farmer training, and its scientists review knowledge cards on this platform.
                """,
                "Karnataka", "Bengaluru Rural", img("photo-1694011772133-dc4b3ff3f24f"), true,
                """
                We confirm that a member is employed by or formally attached to this KVK. A
                review by our staff means one qualified person checked the card — it is not a
                government recommendation.
                """);

        Organisation uni = org("kerala-agricultural-university",
                "Kerala Agricultural University", "university",
                """
                Teaching and research across agronomy, horticulture and fisheries. Students
                summarise published research into plain language for the commons.
                """,
                "Kerala", "Thrissur", img("photo-1683592042069-cb631de451c2"), true,
                """
                We confirm current enrolment or employment. A research summary written by a
                student is a summary, not a university position.
                """);

        Organisation coop = org("alappuzha-inland-fishers",
                "Alappuzha Inland Fishers Collective", "cooperative",
                """
                A small collective of inland and backwater fishers sharing water-quality
                readings, equipment and landing-centre information across Alappuzha.
                """,
                "Kerala", "Alappuzha", img("photo-1666067071621-94fed3a5b0d5"), false,
                """
                We are not yet a registered society, so treat our badge as a local
                introduction rather than formal verification.
                """);

        orgMember(fpo, "kolar_fpo", "admin", "Organisation account");
        orgMember(fpo, "ramesh_kolar", "member", "Member grower, Vemagal");
        orgMember(fpo, "lakshmi_hortic", "member", "Nursery supplier to members");
        orgMember(fpo, "iqbal_machinery", "member", "Custom hiring operator");

        orgMember(kvk, "dr_anita_kvk", "admin", "Horticulture scientist");
        orgMember(kvk, "geeta_soil", "member", "Visiting soil scientist");

        orgMember(uni, "arjun_student", "member", "Final-year student");

        orgMember(coop, "suresh_fisher", "admin", "Founding member");
    }

    private Organisation org(String slug, String name, String type, String description,
                             String state, String district, String imageUrl, boolean verified,
                             String verificationNote) {
        Organisation o = new Organisation(slug, name, type, description.strip(), state, district,
                imageUrl);
        o.verified = verified;
        o.verificationNote = verificationNote.strip().replaceAll("\\s*\\n\\s*", " ");
        Organisation saved = organisations.save(o);
        orgs.put(slug, saved);
        return saved;
    }

    private void orgMember(Organisation organisation, String handle, String role, String title) {
        orgMembers.save(new OrganisationMember(organisation.id, people.get(handle).id, role, title));
        organisation.memberCount = (int) orgMembers.countByOrganisationId(organisation.id);
        organisations.save(organisation);
    }

    // ---------- local terminology ----------

    private void seedGlossary() {
        term("ಅವರೆ", "avare", "kn", "Field bean", "Lablab purpureus", "crop", "Kolar, Karnataka",
                "ramesh_kolar",
                "The bean broadcast through ragi in the mixed-cropping practice recorded on this "
                        + "platform. Sold both as fresh pods and as dried grain.");
        term("ರಾಗಿ", "ragi", "kn", "Finger millet", "Eleusine coracana", "crop", "Karnataka",
                "ramesh_kolar",
                "Staple dryland cereal across south Karnataka. Called nachni in parts of "
                        + "Maharashtra and kezhvaragu in Tamil Nadu.");
        term("ಎಲೆ ಮುದುಡು ರೋಗ", "ele mududu roga", "kn", "Leaf curl", null, "disease",
                "Kolar, Karnataka", "lakshmi_hortic",
                "Used locally for any upward leaf curling in tomato and chilli, which covers "
                        + "both the whitefly-borne viral problem and simple heat stress. The two "
                        + "need completely different responses.");
        term("ಕುರಿ ಗೊಬ್ಬರ", "kuri gobbara", "kn", "Sheep penning manure", null, "practice",
                "Karnataka", "ramesh_kolar",
                "Manure from folding a sheep flock onto a field overnight, usually arranged with "
                        + "a migrating shepherd. Paid per night, not per load.");
        term("ಹುರುಳಿ", "huruli", "kn", "Horse gram", "Macrotyloma uniflorum", "crop", "Karnataka",
                "geeta_soil",
                "Hardy dryland pulse, often the last crop sown when the rains have been poor.");
        term("ಚೆಂಡು ಹೂ", "chendu hoo", "kn", "Marigold", "Tagetes erecta", "crop", "Karnataka",
                "lakshmi_hortic",
                "African marigold grown for festival demand, especially around Dasara.");

        term("ഞാറ്റുവേല", "njattuvela", "ml", "Traditional monsoon planting period", null,
                "practice", "Kerala", "arjun_student",
                "The old Kerala rain calendar: the year is divided into roughly two-week periods, "
                        + "each named after a star, with specific crops sown in specific periods. "
                        + "Still used by older growers to time planting.");
        term("കരിമീൻ", "karimeen", "ml", "Pearl spot", "Etroplus suratensis", "fish",
                "Alappuzha, Kerala", "suresh_fisher",
                "Backwater fish, brackish tolerant. The one most often stocked alongside carp in "
                        + "the ponds around here.");
        term("പൊക്കാളി", "pokkali", "ml", "Saline-tolerant rice system", null, "practice",
                "Kerala", "arjun_student",
                "Alternating rice in the low-salinity season with shrimp in the saline season, on "
                        + "the same field. A traditional system, not a modern rotation.");
        term("വാഴ", "vazha", "ml", "Banana", "Musa species", "crop", "Kerala", "arjun_student",
                "Covers both cooking and dessert types. Nendran is the common cooking variety.");

        term("मुरघास", "murghas", "mr", "Silage", null, "practice", "Maharashtra", "meena_dairy",
                "Fermented green fodder stored for the dry months. Usually maize or sorghum, cut "
                        + "and packed while still green.");
        term("गोठा", "gotha", "mr", "Cattle shed", null, "tool", "Maharashtra", "meena_dairy",
                "The shed itself, but in practice also used for the whole dairy setup — flooring, "
                        + "drainage, feed area and all.");
        term("ज्वारी", "jowari", "mr", "Sorghum", "Sorghum bicolor", "crop", "Maharashtra",
                "meena_dairy",
                "Grown for grain and for fodder. The fodder use matters as much as the grain for "
                        + "a dairy household.");

        term("गोबर खाद", "gobar khad", "hi", "Farmyard manure", null, "practice", "North India",
                "geeta_soil",
                "Composted cattle dung and bedding. Quality varies enormously with how long it "
                        + "was composted and whether it was kept covered.");
        term("हरी खाद", "hari khad", "hi", "Green manure", null, "practice", "North India",
                "geeta_soil",
                "A crop grown specifically to be ploughed back in, usually a legume such as "
                        + "dhaincha or sunhemp.");

        term("பஞ்சகவ்யா", "panchagavya", "ta", "Panchagavya", null, "practice", "Tamil Nadu",
                "arjun_student",
                "A fermented preparation from five cow products. Widely used in organic practice; "
                        + "reported results vary a great deal and are rarely measured.");
        term("கம்பு", "kambu", "ta", "Pearl millet", "Pennisetum glaucum", "crop", "Tamil Nadu",
                "arjun_student",
                "Drought-hardy millet. Called bajra across much of north India.");

        term("పచ్చిరొట్ట", "pachi rotta", "te", "Green manure", null, "practice",
                "Andhra Pradesh, Telangana", "geeta_soil",
                "Same practice as hari khad, usually sunhemp or pillipesara here.");
        term("వేరుశనగ", "verusanaga", "te", "Groundnut", "Arachis hypogaea", "crop",
                "Andhra Pradesh", "geeta_soil",
                "Major rainfed oilseed. Pod development is the stage most sensitive to a dry "
                        + "spell.");
    }

    private void term(String term, String transliteration, String language, String standardName,
                      String scientificName, String category, String region, String handle,
                      String notes) {
        GlossaryTerm g = new GlossaryTerm();
        g.term = term;
        g.transliteration = transliteration;
        g.language = language;
        g.standardName = standardName;
        g.scientificName = scientificName;
        g.category = category;
        g.region = region;
        g.notes = notes;
        g.contributedByHandle = people.get(handle).handle;
        glossary.save(g);
    }

    // ---------- translations ----------

    private void seedTranslations() {
        KnowledgeCard leafCurl = cardByTitlePrefix("Upward leaf curl");
        KnowledgeCard pond = cardByTitlePrefix("Dawn oxygen crash");
        KnowledgeCard marigold = cardByTitlePrefix("Staggered marigold");

        if (leafCurl != null) {
            translation(leafCurl, "kn",
                    "ಕಸಿ ಮಾಡಿದ ಟೊಮ್ಯಾಟೊದಲ್ಲಿ ಎಲೆ ಮೇಲ್ಮುಖವಾಗಿ ಮುದುಡುವುದು: "
                            + "ಬಿಳಿ ನೊಣದ ಸಮಸ್ಯೆಯೇ ಅಥವಾ ಶಾಖದ ಒತ್ತಡವೇ?",
                    "ಕಸಿ ಮಾಡಿದ ಎರಡು ಮೂರು ವಾರಗಳ ನಂತರ ಟೊಮ್ಯಾಟೊದ ಎಳೆಯ ಎಲೆಗಳು ಮೇಲ್ಮುಖವಾಗಿ "
                            + "ಮುದುಡುವುದಕ್ಕೆ ಎರಡು ಬೇರೆ ಬೇರೆ ಕಾರಣಗಳಿವೆ. ಎಲೆ ದಪ್ಪವಾಗಿ ಗಟ್ಟಿಯಾಗಿದ್ದರೆ "
                            + "ಮತ್ತು ಎಲೆಯ ಕೆಳಭಾಗದಲ್ಲಿ ಬಿಳಿ ನೊಣಗಳಿದ್ದರೆ ಅದು ವೈರಸ್ ಸಮಸ್ಯೆ. ಎಲೆ ತೆಳುವಾಗಿದ್ದು "
                            + "ಸಂಜೆ ಸರಿಹೋದರೆ ಅದು ನೀರು ಮತ್ತು ಶಾಖದ ಒತ್ತಡ. ಯಾವುದೇ ಔಷಧಿ ಕೊಳ್ಳುವ ಮೊದಲು "
                            + "ಎಲೆಯ ಕೆಳಭಾಗವನ್ನು ಭೂತಗನ್ನಡಿಯಿಂದ ನೋಡಿ.",
                    null, "lakshmi_hortic", "dr_anita_kvk", "published");
        }

        if (pond != null) {
            translation(pond, "ml",
                    "പച്ചനിറമുള്ള ഉൾനാടൻ കുളങ്ങളിലെ പുലർകാല ഓക്സിജൻ കുറവ്: "
                            + "ഉച്ചയ്ക്കല്ല, സൂര്യോദയത്തിനു മുൻപ് അളക്കുക",
                    "വെളുപ്പിന് മീനുകൾ വെള്ളത്തിന്റെ ഉപരിതലത്തിൽ വന്ന് വായു എടുക്കുകയും "
                            + "ഉച്ചയോടെ സാധാരണ നിലയിലാകുകയും ചെയ്യുന്നത് രോഗമല്ല. പകൽ മുഴുവൻ "
                            + "ഓക്സിജൻ ഉണ്ടാക്കുന്ന പായൽ രാത്രി മുഴുവൻ അത് ഉപയോഗിക്കുന്നതാണ് "
                            + "കാരണം. അതുകൊണ്ട് ഓക്സിജൻ അളക്കേണ്ടത് സൂര്യൻ ഉദിക്കുന്നതിനു "
                            + "തൊട്ടുമുൻപാണ് — ഉച്ചയ്ക്ക് അളന്നാൽ കുഴപ്പമൊന്നും കാണില്ല.",
                    null, "arjun_student", "suresh_fisher", "published");
        }

        if (marigold != null) {
            translation(marigold, "kn",
                    "ಕೋಲಾರ ಭಾಗದಲ್ಲಿ ಹಬ್ಬದ ಬೇಡಿಕೆಗಾಗಿ ಹಂತ ಹಂತವಾಗಿ ಚೆಂಡು ಹೂ ಬಿತ್ತನೆ",
                    "ಮೂರು ವರ್ಷಗಳ ದಾಖಲೆಯ ಪ್ರಕಾರ, ಒಂದೇ ಸಲ ಬಿತ್ತನೆ ಮಾಡಿದರೆ ಇಡೀ ಬೆಳೆ ಒಂದೇ "
                            + "ಹವಾಮಾನ ಮತ್ತು ಒಂದೇ ದರಕ್ಕೆ ಒಳಗಾಗುತ್ತದೆ. ಜೂನ್ ಮಧ್ಯದಿಂದ ಜುಲೈ ಕೊನೆಯವರೆಗೆ "
                            + "ಸುಮಾರು ಎರಡು ವಾರಗಳ ಅಂತರದಲ್ಲಿ ಮೂರು ಬಾರಿ ಬಿತ್ತನೆ ಮಾಡಿದರೆ ಕೂಲಿ ಮತ್ತು "
                            + "ದರದ ಅಪಾಯ ಎರಡೂ ಹಂಚಿಹೋಗುತ್ತವೆ.",
                    null, "lakshmi_hortic", null, "draft");
        }
    }

    private void translation(KnowledgeCard card, String language, String title, String summary,
                             String body, String translatorHandle, String reviewerHandle,
                             String status) {
        CardTranslation t = new CardTranslation();
        t.cardId = card.id;
        t.language = language;
        t.title = title;
        t.summary = summary;
        t.body = body;
        t.translatorHandle = people.get(translatorHandle).handle;
        t.reviewedByHandle = reviewerHandle == null ? null : people.get(reviewerHandle).handle;
        t.status = status;
        t.createdAt = Instant.now().minus(5, ChronoUnit.DAYS);
        t.updatedAt = Instant.now().minus(2, ChronoUnit.DAYS);
        translations.save(t);
    }

    private KnowledgeCard cardByTitlePrefix(String prefix) {
        return cards.findAll().stream()
                .filter(c -> c.title.startsWith(prefix))
                .findFirst().orElse(null);
    }

    // ---------- oral knowledge archive ----------

    private void seedOralArchive() {
        oral("Reading the pre-monsoon sky before sowing ragi",
                "An account of the signs an elder watched for before committing seed to the "
                        + "ground \u2014 ant movement, the direction of the first thunder, and the "
                        + "flowering of a particular tree \u2014 and his own description of which he "
                        + "still trusts and which he has stopped trusting.",
                "Venkataramana Gowda", "Farmer, 78",
                "Has sown ragi on the same land near Vemagal since 1968. Stopped keeping "
                        + "bullocks in 2009 but still sows by hand.",
                "Karnataka", "Kolar", "kn",
                "ಮಳೆ ಬರುವ ಮೊದಲು ನೆಲ ಕಾದು, ಇರುವೆಗಳು ಓಡಾಡಲು ಶುರು ಮಾಡುತ್ತವೆ. ಅವು ತಮ್ಮ "
                        + "ಮೊಟ್ಟೆಗಳನ್ನು ಮೇಲಕ್ಕೆ ಸಾಗಿಸುತ್ತವೆ ಎಂದರೆ ಮಳೆ ಹತ್ತಿರ ಇದೆ. ಅದು ಈಗಲೂ ನಿಜ.\n\n"
                        + "ಆದರೆ ಮೊದಲ ಗುಡುಗು ಯಾವ ದಿಕ್ಕಿನಲ್ಲಿ ಬಂತು ಎನ್ನುವುದರ ಮೇಲೆ ನಾನು ಈಗ ನಂಬುವುದಿಲ್ಲ. "
                        + "ಕಳೆದ ಹತ್ತು ವರ್ಷದಲ್ಲಿ ಅದು ಮೂರು ಸಲ ಸುಳ್ಳಾಗಿದೆ. ನಮ್ಮ ಅಪ್ಪ ಸರಿಯಾದ ದಿಕ್ಕಿನಿಂದ "
                        + "ಗುಡುಗು ಬರುವವರೆಗೂ ಬಿತ್ತುತ್ತಿರಲಿಲ್ಲ. ನಾನು ಅದಕ್ಕೆ ಕಾಯುವುದನ್ನು ನಿಲ್ಲಿಸಿದೆ.\n\n"
                        + "ನಾನು ಈಗಲೂ ನೋಡುವುದು ಹೊಂಗೆ ಮರವನ್ನು. ಅದು ಪೂರ್ತಿ ಹೂ ಬಿಟ್ಟಾಗ ನಾನು ಭೂಮಿ "
                        + "ಹದ ಮಾಡುತ್ತೇನೆ. ಅದು ನನಗೆ ಮೋಸ ಮಾಡಿಲ್ಲ. ಯಾಕೆ ಕೆಲಸ ಮಾಡುತ್ತದೆ ಎಂದು ನನಗೆ "
                        + "ಗೊತ್ತಿಲ್ಲ. ಅದನ್ನು ಕಡೆಗಣಿಸಿದ ವರ್ಷಗಳಲ್ಲಿ ಬೇಗ ಬಿತ್ತಿ ಮತ್ತೆ ಬಿತ್ತಬೇಕಾಯಿತು, "
                        + "ಅಷ್ಟೇ ಗೊತ್ತು.",
                "en",
                "Before the rain comes, the ground heats up and the ants start to move. They "
                        + "carry their eggs upward, and that means the rain is near. That much is "
                        + "still true.\n\n"
                        + "But the first thunder \u2014 which direction it comes from \u2014 I no "
                        + "longer trust. In the last ten years it has been wrong three times. My "
                        + "father would not sow until the thunder came from the proper side. I "
                        + "stopped waiting for that.\n\n"
                        + "What I still watch is the honge tree. When it flowers fully, I prepare "
                        + "the land. It has not failed me. I do not know why it works. I only know "
                        + "that in the years I ignored it, I sowed too early and had to sow again.",
                "ramesh_kolar", 54,
                "I explained that this would go on a public website where anyone can listen and "
                        + "read it, that his name would be shown, and that he could ask me to remove "
                        + "it at any time. He said to use his name, because he wants his "
                        + "grandchildren to hear it.",
                List.of("ragi", "kolar", "karnataka", "kharif", "organic"));

        oral("Njattuvela, and alternating rice with shrimp on one field",
                "A description of the Kerala star-based planting calendar still used to time "
                        + "sowing, and of the pokkali system of growing salt-tolerant rice in one "
                        + "season and shrimp in the next on the same field.",
                "Devaki Amma", "Farmer and fisher, 81",
                "Grew pokkali rice and farmed shrimp on the same field in the Alappuzha "
                        + "backwaters for over fifty years, as her mother did.",
                "Kerala", "Alappuzha", "ml",
                "ഞങ്ങൾ കലണ്ടർ നോക്കിയിരുന്നില്ല. ഞാറ്റുവേല നോക്കിയാണ് നട്ടിരുന്നത്. ഓരോ "
                        + "ഞാറ്റുവേലയ്ക്കും അതിന്റേതായ പണിയുണ്ട്. അമ്മ നക്ഷത്രത്തിന്റെ പേര് "
                        + "പറഞ്ഞാൽ മതി, ആ രണ്ടാഴ്ച എന്ത് നടണം എന്ന് എനിക്ക് അറിയാമായിരുന്നു.\n\n"
                        + "ഉപ്പുവെള്ളം കയറുമ്പോൾ ഞങ്ങൾ ചെമ്മീൻ വളർത്തും. മഴയോടെ ഉപ്പ് പോയാൽ "
                        + "അതേ പാടത്ത് നെല്ല് വിതയ്ക്കും. ഒരേ പാടത്ത് രണ്ടും. ആ മണ്ണിൽ ആരും "
                        + "ഒന്നും ഇട്ടിട്ടില്ല. ചെമ്മീൻ ബാക്കിവെക്കുന്നതാണ് നെല്ലിന് വേണ്ടത്.\n\n"
                        + "ഇപ്പോൾ ആളുകൾ ചോദിക്കും, നെല്ലാണോ ചെമ്മീനാണോ ലാഭം എന്ന്. അത് തെറ്റായ "
                        + "ചോദ്യമാണ്. രണ്ടും പരസ്പരം താങ്ങുകയാണ്. ചെമ്മീൻ മാത്രം വെച്ചാൽ കുറച്ച് "
                        + "വർഷം കഴിയുമ്പോൾ പാടം രണ്ടിനും കൊള്ളില്ല.",
                "en",
                "We did not look at a calendar. We went by njattuvela \u2014 the period each "
                        + "star rules. Every njattuvela has its own work. My mother would say the "
                        + "name of the star and I knew what to plant that fortnight.\n\n"
                        + "When the salt water comes in, we farm shrimp. When the salt goes out "
                        + "with the monsoon, we sow rice in the same field. Both from one field. "
                        + "Nobody added anything to that soil. What the shrimp leave behind is what "
                        + "the rice needs.\n\n"
                        + "Now people ask me which is more profitable, the rice or the shrimp. That "
                        + "is the wrong question. They hold each other up. If you keep only the "
                        + "shrimp, in a few years the field is no good for either.",
                "arjun_student", 21,
                "I visited with her son, explained that the recording would go on a public "
                        + "agricultural archive with her name and district shown, and asked whether "
                        + "she wanted a pseudonym. She said her name was fine. She asked that her "
                        + "exact location not be given, which has been respected.",
                List.of("paddy", "shrimp", "fisheries", "kerala", "alappuzha", "organic"));

        oral("Knowing a cow is going off before she stops eating",
                "What an experienced dairy farmer watches for in the two or three days before a "
                        + "cow visibly falls ill, and his insistence that none of it replaces "
                        + "calling the veterinarian.",
                "Shankar Patil", "Dairy farmer, 74",
                "Kept crossbred and local cows in Kolhapur district for fifty years. Handed the "
                        + "shed to his daughter-in-law in 2021.",
                "Maharashtra", "Kolhapur", "mr",
                "गाय आजारी पडण्याच्या दोन दिवस आधी ती खाणे बंद करत नाही. पण ती कान "
                        + "वेगळ्या पद्धतीने हलवते. दूध थोडे कमी होते, पण एवढे कमी की रोज "
                        + "लिहून ठेवल्याशिवाय लक्षात येत नाही. म्हणून मी रोज लिहून ठेवत होतो.\n\n"
                        + "खाताना ती इतरांपासून थोडी बाजूला उभी राहते. फार लांब नाही, पण "
                        + "त्यांच्यासोबत नाही.\n\n"
                        + "एक गोष्ट मला स्पष्ट सांगायची आहे. हे सगळे तुम्हाला डॉक्टरला लवकर "
                        + "बोलवायला सांगते. काय झाले आहे ते सांगत नाही, आणि हा उपचार नाही. "
                        + "स्वतःचा डोळा पुरेसा आहे असे समजून जनावर गमावलेली माणसे मी पाहिली "
                        + "आहेत. माझा डोळा तुम्हाला फक्त एक दिवस मिळवून देतो. तो दिवस "
                        + "पशुवैद्यकाला आणण्यासाठी वापरा.",
                "en",
                "A cow does not stop eating two days before she falls ill. That is too late. "
                        + "What changes first is smaller than that.\n\n"
                        + "She stands apart from the others at feeding \u2014 not far, just not "
                        + "with them. Her ears move differently, slower and less. The milk drops a "
                        + "little, but so little that you would not notice unless you wrote the "
                        + "number down every day. That is why I wrote it down every day for fifty "
                        + "years.\n\n"
                        + "I want to say one thing clearly. All of this tells you to call the "
                        + "doctor earlier. It does not tell you what is wrong, and it is not a "
                        + "treatment. I have seen people lose an animal because they thought their "
                        + "own eye was enough. My eye only buys you a day. Use that day to fetch "
                        + "the veterinarian.",
                "meena_dairy", 33,
                "He was told this would be published openly with his name and district, used for "
                        + "teaching, and could be taken down on request. He asked that the warning "
                        + "about calling the veterinarian be kept in, which it has been.",
                List.of("dairy", "crossbred-cow", "kolhapur", "maharashtra"));
    }

    private void oral(String title, String summary, String speakerName, String speakerRole,
                      String speakerContext, String state, String district, String language,
                      String transcript, String translationLanguage, String translation,
                      String recordedBy, int daysAgo, String consentNote, List<String> tagSlugs) {
        OralRecord r = new OralRecord();
        r.title = title;
        r.summary = summary;
        r.speakerName = speakerName;
        r.speakerRole = speakerRole;
        r.speakerContext = speakerContext;
        r.state = state;
        r.district = district;
        r.language = language;
        r.transcript = transcript;
        r.translationLanguage = translationLanguage;
        r.translation = translation;
        r.recordedByHandle = people.get(recordedBy).handle;
        r.recordedOn = LocalDate.now().minusDays(daysAgo);
        r.consentConfirmed = true;
        r.consentNote = consentNote;
        r.status = "published";
        r.listenCount = 40 + daysAgo * 3;
        r.createdAt = Instant.now().minus(daysAgo, ChronoUnit.DAYS);
        r.updatedAt = r.createdAt;

        Set<Tag> resolved = new LinkedHashSet<>();
        for (String slug : tagSlugs) {
            Tag t = tagBySlug.get(slug);
            if (t != null) resolved.add(t);
        }
        r.tags = resolved;
        oralRecords.save(r);
    }

    // ---------- follows and notifications ----------

    private void seedFollowsAndNotifications() {
        // Authors follow their own threads; a few others follow along.
        for (Post post : posts.findAll()) {
            follows.save(new PostFollow(post.author.id, post.id));
        }
        followPost("leaf-curl", "dr_anita_kvk", "lakshmi_hortic", "kolar_fpo");
        followPost("ragi-practice", "geeta_soil", "arjun_student", "dr_anita_kvk");
        followPost("pond-oxygen", "arjun_student");
        followPost("terrace-greens", "lakshmi_hortic");

        Post leafCurl = postByKey.get("leaf-curl");
        Post ragi = postByKey.get("ragi-practice");
        Post pond = postByKey.get("pond-oxygen");
        Post terrace = postByKey.get("terrace-greens");

        notify("ramesh_kolar", "card_created", "Your post became a knowledge card",
                "“Tomato leaves curling upward three weeks after transplant” was "
                        + "distilled into a card and reviewed by Dr. Anita Sharma.",
                leafCurl == null ? "/knowledge" : "/posts/" + leafCurl.id, "dr_anita_kvk", 4, true);
        notify("ramesh_kolar", "reply", "New reply on a thread you follow",
                "Geeta Rao: Supporting Anita's framing. If anyone in this community still grows "
                        + "the mix and would sample organic carbon…",
                ragi == null ? "/explore" : "/posts/" + ragi.id, "geeta_soil", 2, false);

        notify("dr_anita_kvk", "reply", "New reply on a thread you follow",
                "Ramesh Gowda: Two-week update. The traps filled up fast on the border side…",
                leafCurl == null ? "/explore" : "/posts/" + leafCurl.id, "ramesh_kolar", 3, false);
        notify("dr_anita_kvk", "translation_added", "A knowledge card was translated",
                "Lakshmi Reddy added a Kannada translation of the tomato leaf-curl card. It is "
                        + "waiting for a second Kannada speaker to review it.",
                "/knowledge", "lakshmi_hortic", 1, false);

        notify("suresh_fisher", "card_created", "Your post became a knowledge card",
                "“Fish gasping at the surface at dawn” was distilled into a card, with "
                        + "the measurement-timing point made the centre of it.",
                pond == null ? "/knowledge" : "/posts/" + pond.id, "arjun_student", 6, true);

        notify("priya_terrace", "card_created", "Your post became a knowledge card",
                "Your two years of terrace records became “What an 80 sq ft terrace can "
                        + "actually supply a household”.",
                terrace == null ? "/knowledge" : "/posts/" + terrace.id, "lakshmi_hortic", 8, true);
        notify("priya_terrace", "report_resolved", "A report you filed was reviewed",
                "Outcome: reviewing — a moderator is checking the azolla claim that was "
                        + "being shared elsewhere.",
                "/moderation", "kolar_fpo", 1, false);

        notify("lakshmi_hortic", "reply", "New reply to your post",
                "Kolar Horticulture FPO: We aggregate flowers from about sixty of our members…",
                "/explore", "kolar_fpo", 5, true);
    }

    private void followPost(String key, String... handles) {
        Post post = postByKey.get(key);
        if (post == null) return;
        for (String handle : handles) {
            Profile profile = people.get(handle);
            if (profile == null || profile.id.equals(post.author.id)) continue;
            if (follows.findByProfileIdAndPostId(profile.id, post.id).isEmpty()) {
                follows.save(new PostFollow(profile.id, post.id));
            }
        }
    }

    private void notify(String handle, String kind, String title, String body, String link,
                        String actorHandle, int daysAgo, boolean read) {
        Notification n = new Notification(people.get(handle).id, kind, title, body, link,
                people.get(actorHandle).handle);
        n.read = read;
        n.createdAt = Instant.now().minus(daysAgo, ChronoUnit.DAYS);
        notifications.save(n);
    }

    // ---------- counters ----------

    private void recount() {
        for (Community c : communities.findAll()) {
            c.memberCount = (int) memberships.countByCommunityId(c.id);
            c.postCount = (int) posts.countByCommunity_Id(c.id);
            communities.save(c);
        }
        for (Post p : posts.findAll()) {
            p.commentCount = (int) comments.countByPost_IdAndStatus(p.id, "published");
            posts.save(p);
        }
    }
}
