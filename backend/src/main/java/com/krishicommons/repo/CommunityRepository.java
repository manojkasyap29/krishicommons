package com.krishicommons.repo;

import com.krishicommons.domain.Community;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface CommunityRepository extends JpaRepository<Community, String> {

    Optional<Community> findBySlug(String slug);

    List<Community> findAllByOrderByNameAsc();

    List<Community> findByParentSlugOrderByNameAsc(String parentSlug);

    List<Community> findByTypeOrderByNameAsc(String type);
}
