package com.krishicommons.service;

import com.krishicommons.common.ApiException;
import com.krishicommons.domain.Comment;
import com.krishicommons.domain.Community;
import com.krishicommons.domain.Post;
import com.krishicommons.domain.Profile;
import com.krishicommons.domain.SavedItem;
import com.krishicommons.domain.Tag;
import com.krishicommons.domain.Vocab;
import com.krishicommons.domain.Vote;
import com.krishicommons.dto.Dtos;
import com.krishicommons.repo.CommentRepository;
import com.krishicommons.repo.CommunityRepository;
import com.krishicommons.domain.PostFollow;
import com.krishicommons.repo.PostFollowRepository;
import com.krishicommons.repo.MediaAssetRepository;
import com.krishicommons.repo.PostRepository;
import com.krishicommons.repo.ProfileRepository;
import com.krishicommons.repo.SavedItemRepository;
import com.krishicommons.repo.TagRepository;
import com.krishicommons.repo.VoteRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Posts, comments, votes, saves and tags — the community layer. */
@Service
public class ContentService {

    private static final Set<String> SIGNALS = Set.of("tried_this", "worked_here", "needs_verification");

    private final PostRepository posts;
    private final CommentRepository comments;
    private final CommunityRepository communities;
    private final TagRepository tags;
    private final VoteRepository votes;
    private final SavedItemRepository saved;
    private final ProfileRepository profiles;
    private final PostFollowRepository follows;
    private final NotificationService notifications;
    private final CommunityService communityService;
    private final MediaAssetRepository media;
    private final AuthService auth;

    public ContentService(PostRepository posts, CommentRepository comments,
                          CommunityRepository communities, TagRepository tags,
                          VoteRepository votes, SavedItemRepository saved,
                          ProfileRepository profiles, PostFollowRepository follows,
                          NotificationService notifications, CommunityService communityService,
                          MediaAssetRepository media, AuthService auth) {
        this.posts = posts;
        this.comments = comments;
        this.communities = communities;
        this.tags = tags;
        this.votes = votes;
        this.saved = saved;
        this.profiles = profiles;
        this.follows = follows;
        this.notifications = notifications;
        this.communityService = communityService;
        this.media = media;
        this.auth = auth;
    }

    // ---------- reads ----------

    @Transactional(readOnly = true)
    public Dtos.PageView<Dtos.PostView> search(String communitySlug, String type, String evidence,
                                               String tagSlug, String q, boolean unanswered,
                                               String sort, int page, int size) {
        String communityId = "";
        if (notBlank(communitySlug)) {
            communityId = communities.findBySlug(communitySlug)
                    .orElseThrow(() -> ApiException.notFound("That community")).id;
        }

        Pageable pageable = PageRequest.of(Math.max(0, page), clamp(size), sortFor(sort));
        Page<Post> result = posts.search(
                communityId,
                safe(type), safe(evidence), safe(tagSlug),
                safe(q).toLowerCase(Locale.ROOT),
                unanswered,
                pageable);

        Set<String> votedIds = votedIds("post");
        Set<String> savedIds = savedIds("post");
        List<Dtos.PostView> items = result.getContent().stream()
                .map(p -> Mapper.post(p, votedIds, savedIds, false))
                .toList();

        return new Dtos.PageView<>(items, result.getNumber(), result.getSize(),
                result.getTotalElements(), result.getTotalPages(), result.hasNext());
    }

    @Transactional
    public Dtos.PostView get(String id) {
        Post post = posts.findById(id).orElseThrow(() -> ApiException.notFound("That post"));
        post.viewCount = post.viewCount + 1;
        posts.save(post);
        return Mapper.post(post, votedIds("post"), savedIds("post"), followedIds(), true);
    }

    @Transactional(readOnly = true)
    public List<Dtos.CommentView> comments(String postId) {
        if (!posts.existsById(postId)) throw ApiException.notFound("That post");
        Set<String> votedIds = votedIds("comment");
        return comments.findByPost_IdAndStatusOrderByCreatedAtAsc(postId, "published").stream()
                .map(c -> Mapper.comment(c, votedIds))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<Dtos.TagView> tags(String category) {
        List<Tag> list = notBlank(category)
                ? tags.findByCategoryOrderByNameAsc(category)
                : tags.findAllByOrderByNameAsc();
        return list.stream().map(Mapper::tag).toList();
    }

    @Transactional(readOnly = true)
    public List<Dtos.PostView> conversionCandidates() {
        Set<String> votedIds = votedIds("post");
        Set<String> savedIds = savedIds("post");
        return posts.findConversionCandidates(PageRequest.of(0, 6)).stream()
                .map(p -> Mapper.post(p, votedIds, savedIds, false))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<Dtos.PostView> savedPosts() {
        String profileId = auth.currentProfileId();
        if (profileId == null) return List.of();
        List<String> ids = saved.findByProfileIdAndTargetType(profileId, "post").stream()
                .map(s -> s.targetId).toList();
        if (ids.isEmpty()) return List.of();
        Set<String> votedIds = votedIds("post");
        Set<String> savedIds = new HashSet<>(ids);
        return posts.findAllById(ids).stream()
                .map(p -> Mapper.post(p, votedIds, savedIds, false))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<Dtos.PostView> byAuthor(String handle) {
        Set<String> votedIds = votedIds("post");
        Set<String> savedIds = savedIds("post");
        return posts.findByAuthor_HandleAndStatusOrderByCreatedAtDesc(handle, "published").stream()
                .map(p -> Mapper.post(p, votedIds, savedIds, false))
                .toList();
    }

    // ---------- writes ----------

    @Transactional
    public Dtos.PostView create(Dtos.CreatePostRequest req) {
        Profile author = auth.requireProfile();

        if (!Vocab.POST_TYPES.contains(req.type())) {
            throw ApiException.badRequest("Unknown post type: " + req.type());
        }
        String evidence = notBlank(req.evidenceLevel()) ? req.evidenceLevel() : Vocab.FIELD_EXPERIENCE;
        if (!Vocab.EVIDENCE_LEVELS.contains(evidence)) {
            throw ApiException.badRequest("Unknown evidence level: " + evidence);
        }
        if (notBlank(req.season()) && !Vocab.SEASONS.contains(req.season())) {
            throw ApiException.badRequest("Unknown season: " + req.season());
        }

        Community community = communityService.requireBySlug(req.communitySlug());

        Post post = new Post();
        post.author = author;
        post.community = community;
        post.type = req.type();
        post.title = req.title().trim();
        post.body = req.body();
        post.evidenceLevel = evidence;
        post.season = blankToNull(req.season());
        post.observedOn = req.observedOn();
        post.imageUrl = blankToNull(req.imageUrl());
        // Null means "image" for the older rows; only a video needs declaring.
        post.mediaKind = "video".equals(req.mediaKind()) ? "video"
                : (post.imageUrl == null ? null : "image");
        post.mediaPosterUrl = blankToNull(req.mediaPosterUrl());
        applyMediaDimensions(post);
        post.language = notBlank(req.language()) ? req.language() : author.primaryLanguage;
        post.tags = resolveTags(req.tags());
        posts.save(post);

        community.postCount = community.postCount + 1;
        communities.save(community);

        ensureFollowing(author.id, post.id);
        award(author, 5);
        return Mapper.post(post, Set.of(), Set.of(), Set.of(post.id), true);
    }

    @Transactional
    public Dtos.CommentView addComment(String postId, Dtos.CreateCommentRequest req) {
        Profile author = auth.requireProfile();
        Post post = posts.findById(postId).orElseThrow(() -> ApiException.notFound("That post"));

        if (notBlank(req.signal()) && !SIGNALS.contains(req.signal())) {
            throw ApiException.badRequest("Unknown signal: " + req.signal());
        }
        if (notBlank(req.parentCommentId()) && !comments.existsById(req.parentCommentId())) {
            throw ApiException.badRequest("The comment you are replying to no longer exists.");
        }

        Comment comment = new Comment();
        comment.post = post;
        comment.author = author;
        comment.parentCommentId = blankToNull(req.parentCommentId());
        comment.body = req.body().trim();
        comment.signal = blankToNull(req.signal());
        comments.save(comment);

        post.commentCount = (int) comments.countByPost_IdAndStatus(post.id, "published");
        posts.save(post);

        // Replying is a statement of interest: you now hear about the rest of the thread.
        ensureFollowing(author.id, post.id);
        notifyThread(post, author, comment.body);

        award(author, 3);
        return Mapper.comment(comment, Set.of());
    }

    /** Notifies the author and everyone following the thread, each at most once. */
    private void notifyThread(Post post, Profile actor, String body) {
        String excerpt = body.length() > 180 ? body.substring(0, 180) + "…" : body;
        String link = "/posts/" + post.id;

        Set<String> recipients = new HashSet<>();
        recipients.add(post.author.id);
        for (PostFollow f : follows.findByPostId(post.id)) {
            recipients.add(f.profileId);
        }
        recipients.remove(actor.id);

        for (String profileId : recipients) {
            boolean isAuthor = profileId.equals(post.author.id);
            notifications.notify(profileId, "reply",
                    isAuthor ? "New reply to your post" : "New reply on a thread you follow",
                    excerpt, link, actor);
        }
    }

    @Transactional
    public Dtos.FollowResponse toggleFollow(String postId) {
        Profile profile = auth.requireProfile();
        if (!posts.existsById(postId)) throw ApiException.notFound("That post");

        var existing = follows.findByProfileIdAndPostId(profile.id, postId);
        if (existing.isPresent()) {
            follows.delete(existing.get());
            return new Dtos.FollowResponse(false);
        }
        follows.save(new PostFollow(profile.id, postId));
        return new Dtos.FollowResponse(true);
    }

    private void ensureFollowing(String profileId, String postId) {
        if (follows.findByProfileIdAndPostId(profileId, postId).isEmpty()) {
            follows.save(new PostFollow(profileId, postId));
        }
    }

    Set<String> followedIds() {
        String profileId = auth.currentProfileId();
        if (profileId == null) return Set.of();
        Set<String> ids = new HashSet<>();
        for (PostFollow f : follows.findByProfileId(profileId)) {
            ids.add(f.postId);
        }
        return ids;
    }

    @Transactional
    public Dtos.VoteResponse votePost(String postId) {
        Profile profile = auth.requireProfile();
        Post post = posts.findById(postId).orElseThrow(() -> ApiException.notFound("That post"));

        var existing = votes.findByProfileIdAndTargetTypeAndTargetId(profile.id, "post", postId);
        boolean voted;
        if (existing.isPresent()) {
            votes.delete(existing.get());
            post.upvotes = Math.max(0, post.upvotes - 1);
            voted = false;
        } else {
            votes.save(new Vote(profile.id, "post", postId));
            post.upvotes = post.upvotes + 1;
            voted = true;
            if (!post.author.id.equals(profile.id)) award(post.author, 2);
        }
        posts.save(post);
        return new Dtos.VoteResponse(post.upvotes, voted);
    }

    @Transactional
    public Dtos.VoteResponse voteComment(String commentId) {
        Profile profile = auth.requireProfile();
        Comment comment = comments.findById(commentId)
                .orElseThrow(() -> ApiException.notFound("That comment"));

        var existing = votes.findByProfileIdAndTargetTypeAndTargetId(profile.id, "comment", commentId);
        boolean voted;
        if (existing.isPresent()) {
            votes.delete(existing.get());
            comment.upvotes = Math.max(0, comment.upvotes - 1);
            voted = false;
        } else {
            votes.save(new Vote(profile.id, "comment", commentId));
            comment.upvotes = comment.upvotes + 1;
            voted = true;
            if (!comment.author.id.equals(profile.id)) award(comment.author, 2);
        }
        comments.save(comment);
        return new Dtos.VoteResponse(comment.upvotes, voted);
    }

    @Transactional
    public Dtos.SaveResponse toggleSave(String targetType, String targetId) {
        Profile profile = auth.requireProfile();
        var existing = saved.findByProfileIdAndTargetTypeAndTargetId(profile.id, targetType, targetId);
        if (existing.isPresent()) {
            saved.delete(existing.get());
            return new Dtos.SaveResponse(false);
        }
        saved.save(new SavedItem(profile.id, targetType, targetId));
        return new Dtos.SaveResponse(true);
    }

    // ---------- helpers ----------

    Set<Tag> resolveTags(List<String> slugs) {
        Set<Tag> resolved = new LinkedHashSet<>();
        if (slugs == null) return resolved;
        for (String raw : slugs) {
            if (raw == null || raw.isBlank()) continue;
            String slug = raw.trim().toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "-")
                    .replaceAll("^-+|-+$", "");
            if (slug.isEmpty()) continue;
            Tag tag = tags.findBySlug(slug).orElseGet(() -> {
                String name = slug.replace('-', ' ');
                return tags.save(new Tag(slug, name.substring(0, 1).toUpperCase(Locale.ROOT)
                        + name.substring(1), "other"));
            });
            tag.useCount = tag.useCount + 1;
            tags.save(tag);
            resolved.add(tag);
        }
        return resolved;
    }

    Set<String> votedIds(String targetType) {
        String profileId = auth.currentProfileId();
        if (profileId == null) return Set.of();
        Set<String> ids = new HashSet<>();
        for (Vote v : votes.findByProfileIdAndTargetType(profileId, targetType)) {
            ids.add(v.targetId);
        }
        return ids;
    }

    Set<String> savedIds(String targetType) {
        String profileId = auth.currentProfileId();
        if (profileId == null) return Set.of();
        Set<String> ids = new HashSet<>();
        for (SavedItem s : saved.findByProfileIdAndTargetType(profileId, targetType)) {
            ids.add(s.targetId);
        }
        return ids;
    }

    private void award(Profile profile, int points) {
        profile.reputation = profile.reputation + points;
        profiles.save(profile);
    }

    private static Sort sortFor(String sort) {
        if ("useful".equals(sort)) return Sort.by(Sort.Direction.DESC, "upvotes");
        if ("discussed".equals(sort)) return Sort.by(Sort.Direction.DESC, "commentCount");
        return Sort.by(Sort.Direction.DESC, "createdAt");
    }

    private static int clamp(int size) {
        if (size <= 0) return 12;
        return Math.min(size, 50);
    }

    private static String safe(String value) {
        return value == null ? "" : value.trim();
    }

    /**
     * Copy the measured dimensions and the thumbnail across from the uploaded asset.
     *
     * The media worker already measures every image it processes; without those numbers
     * reaching the feed, the browser cannot reserve space for a photograph and every
     * image that loads shoves the rest of the page downward. Looking them up here, once
     * at post time, keeps the feed query free of a join.
     *
     * Everything about this is best-effort. If the URL is not one of ours, or the worker
     * has not finished, the fields stay null and the client falls back to a default
     * aspect ratio — a slightly wrong box is far better than a failed post.
     */
    private void applyMediaDimensions(Post post) {
        String mediaId = mediaIdFrom(post.imageUrl);
        if (mediaId == null) return;

        media.findById(mediaId).ifPresent(asset -> {
            if (asset.width > 0 && asset.height > 0) {
                post.imageWidth = asset.width;
                post.imageHeight = asset.height;
            }
            if (asset.thumbKey != null) {
                post.thumbUrl = "/api/v1/media/" + asset.id + "/thumb";
            }
        });
    }

    /** Pulls the asset id out of "/api/v1/media/{id}", or null for any other URL. */
    private static String mediaIdFrom(String url) {
        if (url == null) return null;
        int at = url.indexOf("/api/v1/media/");
        if (at < 0) return null;
        String tail = url.substring(at + "/api/v1/media/".length());
        int slash = tail.indexOf('/');
        if (slash >= 0) tail = tail.substring(0, slash);
        int query = tail.indexOf('?');
        if (query >= 0) tail = tail.substring(0, query);
        return tail.isBlank() ? null : tail;
    }

    private static boolean notBlank(String value) {
        return value != null && !value.isBlank();
    }

    private static String blankToNull(String value) {
        return notBlank(value) ? value.trim() : null;
    }
}
