package com.krishicommons.repo;

import com.krishicommons.domain.OrganisationMember;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface OrganisationMemberRepository extends JpaRepository<OrganisationMember, String> {

    List<OrganisationMember> findByOrganisationId(String organisationId);

    List<OrganisationMember> findByProfileId(String profileId);

    Optional<OrganisationMember> findByOrganisationIdAndProfileId(String organisationId,
                                                                  String profileId);

    long countByOrganisationId(String organisationId);
}
