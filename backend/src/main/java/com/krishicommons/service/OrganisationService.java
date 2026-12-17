package com.krishicommons.service;

import com.krishicommons.common.ApiException;
import com.krishicommons.domain.Organisation;
import com.krishicommons.domain.OrganisationMember;
import com.krishicommons.domain.Profile;
import com.krishicommons.dto.Dtos;
import com.krishicommons.repo.OrganisationMemberRepository;
import com.krishicommons.repo.OrganisationRepository;
import com.krishicommons.repo.ProfileRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

/**
 * Organisation pages — FPOs, co-operatives, KVKs, universities and NGOs.
 *
 * These exist to make verification social rather than bureaucratic. Rather than asking a
 * farmer to upload land records, the commons lets an organisation that already knows them
 * say so publicly, and shows what that organisation is willing to vouch for.
 */
@Service
public class OrganisationService {

    private final OrganisationRepository organisations;
    private final OrganisationMemberRepository members;
    private final ProfileRepository profiles;
    private final ContentService content;

    public OrganisationService(OrganisationRepository organisations,
                               OrganisationMemberRepository members,
                               ProfileRepository profiles, ContentService content) {
        this.organisations = organisations;
        this.members = members;
        this.profiles = profiles;
        this.content = content;
    }

    @Transactional(readOnly = true)
    public List<Dtos.OrganisationView> list() {
        return organisations.findAllByOrderByNameAsc().stream().map(Mapper::organisation).toList();
    }

    @Transactional(readOnly = true)
    public Dtos.OrganisationDetail get(String slug) {
        Organisation organisation = organisations.findBySlug(slug)
                .orElseThrow(() -> ApiException.notFound("That organisation"));

        List<Dtos.OrgMemberView> memberViews = new ArrayList<>();
        List<Dtos.PostView> recentPosts = new ArrayList<>();

        for (OrganisationMember m : members.findByOrganisationId(organisation.id)) {
            Profile profile = profiles.findById(m.profileId).orElse(null);
            if (profile == null) continue;
            memberViews.add(new Dtos.OrgMemberView(Mapper.profile(profile), m.role, m.title));
        }

        memberViews.sort((a, b) -> {
            int byRole = Boolean.compare(!"admin".equals(a.role()), !"admin".equals(b.role()));
            if (byRole != 0) return byRole;
            return Integer.compare(b.profile().reputation(), a.profile().reputation());
        });

        // The organisation's public work is simply what its members have contributed.
        for (Dtos.OrgMemberView m : memberViews) {
            for (Dtos.PostView post : content.byAuthor(m.profile().handle())) {
                if (recentPosts.size() >= 12) break;
                recentPosts.add(post);
            }
        }
        recentPosts.sort((a, b) -> b.createdAt().compareTo(a.createdAt()));

        return new Dtos.OrganisationDetail(Mapper.organisation(organisation), memberViews,
                recentPosts.size() > 8 ? recentPosts.subList(0, 8) : recentPosts);
    }

    @Transactional(readOnly = true)
    public List<Dtos.OrganisationView> forProfile(String handle) {
        Profile profile = profiles.findByHandle(handle)
                .orElseThrow(() -> ApiException.notFound("That contributor"));
        List<Dtos.OrganisationView> out = new ArrayList<>();
        for (OrganisationMember m : members.findByProfileId(profile.id)) {
            organisations.findById(m.organisationId)
                    .ifPresent(o -> out.add(Mapper.organisation(o)));
        }
        return out;
    }
}
