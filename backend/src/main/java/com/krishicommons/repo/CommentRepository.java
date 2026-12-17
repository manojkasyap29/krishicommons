package com.krishicommons.repo;

import com.krishicommons.domain.Comment;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface CommentRepository extends JpaRepository<Comment, String> {

    List<Comment> findByPost_IdAndStatusOrderByCreatedAtAsc(String postId, String status);

    long countByPost_IdAndStatus(String postId, String status);

    List<Comment> findByAuthor_HandleOrderByCreatedAtDesc(String handle);
}
