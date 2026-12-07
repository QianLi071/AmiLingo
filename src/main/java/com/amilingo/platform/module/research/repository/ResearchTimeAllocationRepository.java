package com.amilingo.platform.module.research.repository;
import com.amilingo.platform.module.research.entity.ResearchTimeAllocation;
import org.springframework.data.jpa.repository.JpaRepository;
import java.time.LocalDate;
import java.util.List;
public interface ResearchTimeAllocationRepository extends JpaRepository<ResearchTimeAllocation, Long> {
    List<ResearchTimeAllocation> findByUserIdAndPlannedDateBetweenOrderByPlannedDateAsc(Long userId, LocalDate start, LocalDate end);
}
