package com.krishicommons.repo;

import com.krishicommons.domain.PostFollow;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface PostFollowRepository extends JpaRepository<PostFollow, String> {

    Optional<PostFollow> findByProfileIdAndPostId(String profileId, String postId);

    List<PostFollow> findByPostId(String postId);

    List<PostFollow> findByProfileId(String profileId);
}
