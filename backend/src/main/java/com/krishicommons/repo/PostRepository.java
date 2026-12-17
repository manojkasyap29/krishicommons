package com.krishicommons.repo;

import com.krishicommons.domain.Post;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface PostRepository extends JpaRepository<Post, String> {

    /**
     * One filter query behind the whole discovery surface. An empty string means
     * "no filter on this axis" — it keeps the SQL a single prepared statement and avoids
     * untyped-null comparisons.
     */
    @Query(value = """
            select distinct p from Post p left join p.tags t
            where p.status = 'published'
              and (:communityId = '' or p.community.id = :communityId)
              and (:type = '' or p.type = :type)
              and (:evidence = '' or p.evidenceLevel = :evidence)
              and (:tagSlug = '' or t.slug = :tagSlug)
              and (:q = '' or lower(p.title) like concat('%', :q, '%')
                           or lower(p.body) like concat('%', :q, '%'))
              and (:unanswered = false or p.commentCount = 0)
            """,
            countQuery = """
            select count(distinct p) from Post p left join p.tags t
            where p.status = 'published'
              and (:communityId = '' or p.community.id = :communityId)
              and (:type = '' or p.type = :type)
              and (:evidence = '' or p.evidenceLevel = :evidence)
              and (:tagSlug = '' or t.slug = :tagSlug)
              and (:q = '' or lower(p.title) like concat('%', :q, '%')
                           or lower(p.body) like concat('%', :q, '%'))
              and (:unanswered = false or p.commentCount = 0)
            """)
    Page<Post> search(@Param("communityId") String communityId,
                      @Param("type") String type,
                      @Param("evidence") String evidence,
                      @Param("tagSlug") String tagSlug,
                      @Param("q") String q,
                      @Param("unanswered") boolean unanswered,
                      Pageable pageable);

    List<Post> findTop5ByStatusOrderByUpvotesDesc(String status);

    List<Post> findByTypeAndStatusOrderByCreatedAtDesc(String type, String status);

    /** Unanswered questions, oldest first — the ones that have been waiting longest. */
    @Query("""
            select p from Post p
            where p.status = 'published' and p.type = 'question' and p.commentCount = 0
            order by p.createdAt asc
            """)
    List<Post> findUnansweredQuestions(Pageable pageable);

    List<Post> findByAuthor_HandleAndStatusOrderByCreatedAtDesc(String handle, String status);

    long countByCommunity_Id(String communityId);

    long countByStatus(String status);

    /** Threads a moderator could still turn into a knowledge card. */
    @Query("""
            select p from Post p
            where p.status = 'published' and p.knowledgeCardId is null
              and p.commentCount >= 1
              and p.type in ('field_note','how_to','local_practice','experiment','question')
            order by (p.upvotes + p.commentCount) desc
            """)
    List<Post> findConversionCandidates(Pageable pageable);
}
