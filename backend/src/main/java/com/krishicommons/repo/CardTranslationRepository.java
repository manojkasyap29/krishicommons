package com.krishicommons.repo;

import com.krishicommons.domain.CardTranslation;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface CardTranslationRepository extends JpaRepository<CardTranslation, String> {

    List<CardTranslation> findByCardIdOrderByLanguageAsc(String cardId);

    Optional<CardTranslation> findByCardIdAndLanguage(String cardId, String language);

    long countByStatus(String status);

    List<CardTranslation> findByStatusOrderByCreatedAtDesc(String status);
}
