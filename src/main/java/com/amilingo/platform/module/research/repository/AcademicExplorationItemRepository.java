package com.amilingo.platform.module.research.repository;
import com.amilingo.platform.module.research.entity.AcademicExplorationItem;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
public interface AcademicExplorationItemRepository extends JpaRepository<AcademicExplorationItem,Long> {
    List<AcademicExplorationItem> findByUserIdOrderByCreatedAtAscIdAsc(Long userId);
}
