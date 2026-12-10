package com.amilingo.platform.module.contest.repository;

import com.amilingo.platform.module.contest.entity.ContestProfile;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface ContestProfileRepository extends JpaRepository<ContestProfile, Long> {

    Optional<ContestProfile> findByUserId(Long userId);
}