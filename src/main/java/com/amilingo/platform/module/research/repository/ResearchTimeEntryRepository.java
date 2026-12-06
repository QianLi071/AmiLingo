package com.amilingo.platform.module.research.repository;
import com.amilingo.platform.module.research.entity.ResearchTimeEntry;
import org.springframework.data.jpa.repository.JpaRepository;
import java.time.LocalDate;
import java.util.List;
public interface ResearchTimeEntryRepository extends JpaRepository<ResearchTimeEntry, Long> {
    List<ResearchTimeEntry> findByUserIdAndWorkDateBetweenOrderByWorkDateAsc(Long userId, LocalDate start, LocalDate end);
}
