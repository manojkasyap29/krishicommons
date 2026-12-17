package com.krishicommons.repo;

import com.krishicommons.domain.KnowledgeCardSource;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface KnowledgeCardSourceRepository extends JpaRepository<KnowledgeCardSource, String> {

    List<KnowledgeCardSource> findByCardId(String cardId);

    long countByCardId(String cardId);
}
