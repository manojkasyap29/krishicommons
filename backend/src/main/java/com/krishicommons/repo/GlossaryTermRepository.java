package com.krishicommons.repo;

import com.krishicommons.domain.GlossaryTerm;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface GlossaryTermRepository extends JpaRepository<GlossaryTerm, String> {

    /**
     * Searches the local term, its transliteration and the standard name together — the
     * whole point is that someone can arrive with any one of the three.
     */
    @Query("""
            select g from GlossaryTerm g
            where (:category = '' or g.category = :category)
              and (:language = '' or g.language = :language)
              and (:q = '' or lower(g.term) like concat('%', :q, '%')
                           or lower(g.transliteration) like concat('%', :q, '%')
                           or lower(g.standardName) like concat('%', :q, '%')
                           or lower(g.scientificName) like concat('%', :q, '%'))
            order by g.standardName asc
            """)
    List<GlossaryTerm> search(@Param("q") String q,
                              @Param("category") String category,
                              @Param("language") String language);

    long countByLanguage(String language);
}
