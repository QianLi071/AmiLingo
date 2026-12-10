package com.amilingo.platform.module.research.repository;
import com.amilingo.platform.module.research.entity.ResearchTimeBlock;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
public interface ResearchTimeBlockRepository extends JpaRepository<ResearchTimeBlock, Long> {
    List<ResearchTimeBlock> findByUserIdOrderByDayOfWeekAscStartMinuteAsc(Long userId);
    void deleteByUserId(Long userId);
}
