package com.krishicommons.web;

import com.krishicommons.domain.Vocab;
import com.krishicommons.dto.Dtos;
import com.krishicommons.service.PlatformService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1")
public class PlatformController {

    private final PlatformService platform;

    public PlatformController(PlatformService platform) {
        this.platform = platform;
    }

    @GetMapping("/stats")
    public Dtos.StatsView stats() {
        return platform.stats();
    }

    @GetMapping("/search")
    public Dtos.SearchResults search(@RequestParam(required = false) String q) {
        return platform.search(q);
    }

    @GetMapping("/profiles/{handle}")
    public Dtos.ProfileView profile(@PathVariable String handle) {
        return platform.profile(handle);
    }

    @GetMapping("/contributors")
    public List<Dtos.ProfileView> contributors() {
        return platform.topContributors();
    }

    @PostMapping("/reports")
    public Dtos.ReportView report(@Valid @RequestBody Dtos.CreateReportRequest body) {
        return platform.createReport(body);
    }

    @GetMapping("/moderation/reports")
    public List<Dtos.ReportView> reports(@RequestParam(required = false) String status) {
        return platform.reports(status);
    }

    @PostMapping("/moderation/reports/{id}/resolve")
    public Dtos.ReportView resolve(@PathVariable String id,
                                   @Valid @RequestBody Dtos.ResolveReportRequest body) {
        return platform.resolveReport(id, body);
    }

    /** The controlled vocabulary, so the client never hard-codes these lists. */
    @GetMapping("/meta")
    public Map<String, Object> meta() {
        return Map.of(
                "postTypes", List.of(Vocab.QUESTION, Vocab.FIELD_NOTE, Vocab.HOW_TO,
                        Vocab.EXPERIMENT, Vocab.LOCAL_PRACTICE, Vocab.OPPORTUNITY,
                        Vocab.RESEARCH_SUMMARY, Vocab.ALERT),
                "evidenceLevels", List.of(Vocab.FIELD_EXPERIENCE, Vocab.COMMUNITY_CONFIRMED,
                        Vocab.EXPERT_REVIEWED, Vocab.RESEARCH_BACKED),
                "seasons", List.of("kharif", "rabi", "zaid", "perennial", "year_round", "other"),
                "roles", Vocab.ROLES,
                "verificationLevels", Vocab.VERIFICATION_LEVELS,
                "reportReasons", List.of("misinformation", "spam_or_promotion", "abusive",
                        "off_topic", "scam", "other"),
                "signals", List.of("tried_this", "worked_here", "needs_verification"));
    }
}
