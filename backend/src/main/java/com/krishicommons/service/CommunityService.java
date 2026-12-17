package com.krishicommons.service;

import com.krishicommons.common.ApiException;
import com.krishicommons.domain.Community;
import com.krishicommons.domain.Membership;
import com.krishicommons.domain.Profile;
import com.krishicommons.dto.Dtos;
import com.krishicommons.repo.CommunityRepository;
import com.krishicommons.repo.MembershipRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
public class CommunityService {

    private final CommunityRepository communities;
    private final MembershipRepository memberships;
    private final AuthService auth;

    public CommunityService(CommunityRepository communities, MembershipRepository memberships,
                            AuthService auth) {
        this.communities = communities;
        this.memberships = memberships;
        this.auth = auth;
    }

    @Transactional(readOnly = true)
    public List<Dtos.CommunityView> list() {
        Set<String> joined = joinedIds();
        return communities.findAllByOrderByNameAsc().stream()
                .map(c -> Mapper.community(c, joined.contains(c.id)))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<Dtos.CommunityView> myCommunities() {
        Set<String> joined = joinedIds();
        if (joined.isEmpty()) return List.of();
        return communities.findAllById(joined).stream()
                .map(c -> Mapper.community(c, true))
                .toList();
    }

    @Transactional(readOnly = true)
    public Dtos.CommunityView get(String slug) {
        Community community = communities.findBySlug(slug)
                .orElseThrow(() -> ApiException.notFound("That community"));
        return Mapper.community(community, joinedIds().contains(community.id));
    }

    @Transactional
    public Dtos.CommunityView toggleMembership(String slug) {
        Profile profile = auth.requireProfile();
        Community community = communities.findBySlug(slug)
                .orElseThrow(() -> ApiException.notFound("That community"));

        var existing = memberships.findByProfileIdAndCommunityId(profile.id, community.id);
        boolean joined;
        if (existing.isPresent()) {
            memberships.delete(existing.get());
            community.memberCount = Math.max(0, community.memberCount - 1);
            joined = false;
        } else {
            memberships.save(new Membership(profile.id, community.id, "member"));
            community.memberCount = community.memberCount + 1;
            joined = true;
        }
        communities.save(community);
        return Mapper.community(community, joined);
    }

    Community requireBySlug(String slug) {
        return communities.findBySlug(slug)
                .orElseThrow(() -> ApiException.badRequest("Unknown community: " + slug));
    }

    private Set<String> joinedIds() {
        String profileId = auth.currentProfileId();
        if (profileId == null) return Set.of();
        Set<String> ids = new HashSet<>();
        for (Membership m : memberships.findByProfileId(profileId)) {
            ids.add(m.communityId);
        }
        return ids;
    }
}
