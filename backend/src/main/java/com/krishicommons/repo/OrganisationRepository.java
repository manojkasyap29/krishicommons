package com.krishicommons.repo;

import com.krishicommons.domain.Organisation;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface OrganisationRepository extends JpaRepository<Organisation, String> {

    Optional<Organisation> findBySlug(String slug);

    List<Organisation> findAllByOrderByNameAsc();

    List<Organisation> findByTypeOrderByNameAsc(String type);
}
