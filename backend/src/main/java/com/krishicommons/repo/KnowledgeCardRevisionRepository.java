package com.krishicommons.repo;

import com.krishicommons.domain.KnowledgeCardRevision;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface KnowledgeCardRevisionRepository extends JpaRepository<KnowledgeCardRevision, String> {

    List<KnowledgeCardRevision> findByCardIdOrderByVersionDesc(String cardId);
}
