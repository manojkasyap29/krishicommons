package com.krishicommons.repo;

import com.krishicommons.domain.KnowledgeCard;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface KnowledgeCardRepository extends JpaRepository<KnowledgeCard, String> {

    @Query(value = """
            select distinct c from KnowledgeCard c left join c.tags t
            where (:status = '' or c.status = :status)
              and (:evidence = '' or c.evidenceLevel = :evidence)
              and (:tagSlug = '' or t.slug = :tagSlug)
              and (:q = '' or lower(c.title) like concat('%', :q, '%')
                           or lower(c.summary) like concat('%', :q, '%')
                           or lower(c.body) like concat('%', :q, '%'))
            """,
            countQuery = """
            select count(distinct c) from KnowledgeCard c left join c.tags t
            where (:status = '' or c.status = :status)
              and (:evidence = '' or c.evidenceLevel = :evidence)
              and (:tagSlug = '' or t.slug = :tagSlug)
              and (:q = '' or lower(c.title) like concat('%', :q, '%')
                           or lower(c.summary) like concat('%', :q, '%')
                           or lower(c.body) like concat('%', :q, '%'))
            """)
    Page<KnowledgeCard> search(@Param("status") String status,
                               @Param("evidence") String evidence,
                               @Param("tagSlug") String tagSlug,
                               @Param("q") String q,
                               Pageable pageable);

    List<KnowledgeCard> findByStatusOrderByUpdatedAtDesc(String status);

    List<KnowledgeCard> findTop4ByStatusOrderByViewCountDesc(String status);

    long countByStatus(String status);
}
