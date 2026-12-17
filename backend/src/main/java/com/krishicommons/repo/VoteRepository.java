package com.krishicommons.repo;

import com.krishicommons.domain.Vote;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface VoteRepository extends JpaRepository<Vote, String> {

    Optional<Vote> findByProfileIdAndTargetTypeAndTargetId(String profileId, String targetType,
                                                           String targetId);

    List<Vote> findByProfileIdAndTargetType(String profileId, String targetType);
}
