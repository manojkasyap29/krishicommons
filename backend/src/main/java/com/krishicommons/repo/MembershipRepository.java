package com.krishicommons.repo;

import com.krishicommons.domain.Membership;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface MembershipRepository extends JpaRepository<Membership, String> {

    Optional<Membership> findByProfileIdAndCommunityId(String profileId, String communityId);

    List<Membership> findByProfileId(String profileId);

    List<Membership> findByCommunityId(String communityId);

    long countByCommunityId(String communityId);
}
