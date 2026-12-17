package com.krishicommons.repo;

import com.krishicommons.domain.SavedItem;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface SavedItemRepository extends JpaRepository<SavedItem, String> {

    Optional<SavedItem> findByProfileIdAndTargetTypeAndTargetId(String profileId, String targetType,
                                                                String targetId);

    List<SavedItem> findByProfileIdOrderByCreatedAtDesc(String profileId);

    List<SavedItem> findByProfileIdAndTargetType(String profileId, String targetType);
}
