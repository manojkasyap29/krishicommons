package com.krishicommons.web;

import com.krishicommons.dto.Dtos;
import com.krishicommons.service.CommunityService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/communities")
public class CommunityController {

    private final CommunityService communities;

    public CommunityController(CommunityService communities) {
        this.communities = communities;
    }

    @GetMapping
    public List<Dtos.CommunityView> list() {
        return communities.list();
    }

    @GetMapping("/mine")
    public List<Dtos.CommunityView> mine() {
        return communities.myCommunities();
    }

    @GetMapping("/{slug}")
    public Dtos.CommunityView get(@PathVariable String slug) {
        return communities.get(slug);
    }

    @PostMapping("/{slug}/membership")
    public Dtos.CommunityView toggleMembership(@PathVariable String slug) {
        return communities.toggleMembership(slug);
    }
}
