package com.krishicommons.web;

import com.krishicommons.dto.Dtos;
import com.krishicommons.service.ContentService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1")
public class ContentController {

    private final ContentService content;

    public ContentController(ContentService content) {
        this.content = content;
    }

    @GetMapping("/posts")
    public Dtos.PageView<Dtos.PostView> search(
            @RequestParam(required = false) String community,
            @RequestParam(required = false) String type,
            @RequestParam(required = false) String evidence,
            @RequestParam(required = false) String tag,
            @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "false") boolean unanswered,
            @RequestParam(defaultValue = "recent") String sort,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "12") int size) {
        return content.search(community, type, evidence, tag, q, unanswered, sort, page, size);
    }

    @GetMapping("/posts/saved")
    public List<Dtos.PostView> saved() {
        return content.savedPosts();
    }

    @GetMapping("/posts/conversion-candidates")
    public List<Dtos.PostView> conversionCandidates() {
        return content.conversionCandidates();
    }

    @GetMapping("/posts/{id}")
    public Dtos.PostView get(@PathVariable String id) {
        return content.get(id);
    }

    @PostMapping("/posts")
    public Dtos.PostView create(@Valid @RequestBody Dtos.CreatePostRequest body) {
        return content.create(body);
    }

    @PostMapping("/posts/{id}/vote")
    public Dtos.VoteResponse votePost(@PathVariable String id) {
        return content.votePost(id);
    }

    @PostMapping("/posts/{id}/save")
    public Dtos.SaveResponse savePost(@PathVariable String id) {
        return content.toggleSave("post", id);
    }

    @PostMapping("/posts/{id}/follow")
    public Dtos.FollowResponse followPost(@PathVariable String id) {
        return content.toggleFollow(id);
    }

    @GetMapping("/posts/{id}/comments")
    public List<Dtos.CommentView> comments(@PathVariable String id) {
        return content.comments(id);
    }

    @PostMapping("/posts/{id}/comments")
    public Dtos.CommentView addComment(@PathVariable String id,
                                       @Valid @RequestBody Dtos.CreateCommentRequest body) {
        return content.addComment(id, body);
    }

    @PostMapping("/comments/{id}/vote")
    public Dtos.VoteResponse voteComment(@PathVariable String id) {
        return content.voteComment(id);
    }

    @GetMapping("/tags")
    public List<Dtos.TagView> tags(@RequestParam(required = false) String category) {
        return content.tags(category);
    }

    @GetMapping("/profiles/{handle}/posts")
    public List<Dtos.PostView> byAuthor(@PathVariable String handle) {
        return content.byAuthor(handle);
    }
}
