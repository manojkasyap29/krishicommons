package com.krishicommons.repo;

import com.krishicommons.domain.Profile;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ProfileRepository extends JpaRepository<Profile, String> {

    Optional<Profile> findByHandle(String handle);

    Optional<Profile> findByPhone(String phone);

    boolean existsByHandle(String handle);

    List<Profile> findTop8ByOrderByReputationDesc();
}
