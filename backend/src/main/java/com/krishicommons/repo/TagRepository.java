package com.krishicommons.repo;

import com.krishicommons.domain.Tag;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface TagRepository extends JpaRepository<Tag, String> {

    Optional<Tag> findBySlug(String slug);

    List<Tag> findBySlugIn(Collection<String> slugs);

    List<Tag> findAllByOrderByNameAsc();

    List<Tag> findByCategoryOrderByNameAsc(String category);

    List<Tag> findTop14ByOrderByUseCountDesc();
}
