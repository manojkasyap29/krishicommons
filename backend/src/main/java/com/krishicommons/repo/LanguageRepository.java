package com.krishicommons.repo;

import com.krishicommons.domain.Language;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface LanguageRepository extends JpaRepository<Language, String> {

    List<Language> findByActiveTrueOrderByPositionAsc();
}
