package com.krishicommons.repo;

import com.krishicommons.domain.OralRecord;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface OralRecordRepository extends JpaRepository<OralRecord, String> {

    @Query("""
            select distinct r from OralRecord r left join r.tags t
            where (:status = '' or r.status = :status)
              and (:language = '' or r.language = :language)
              and (:tagSlug = '' or t.slug = :tagSlug)
              and (:q = '' or lower(r.title) like concat('%', :q, '%')
                           or lower(r.summary) like concat('%', :q, '%')
                           or lower(r.transcript) like concat('%', :q, '%')
                           or lower(r.translation) like concat('%', :q, '%')
                           or lower(r.speakerName) like concat('%', :q, '%'))
            order by r.createdAt desc
            """)
    List<OralRecord> search(@Param("q") String q,
                            @Param("status") String status,
                            @Param("language") String language,
                            @Param("tagSlug") String tagSlug);

    long countByStatus(String status);

    List<OralRecord> findTop3ByStatusOrderByCreatedAtDesc(String status);
}
