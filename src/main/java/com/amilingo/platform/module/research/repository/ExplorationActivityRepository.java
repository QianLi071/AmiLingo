package com.amilingo.platform.module.research.repository;
import com.amilingo.platform.module.research.entity.ExplorationActivity;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
public interface ExplorationActivityRepository extends JpaRepository<ExplorationActivity,Long>{List<ExplorationActivity> findByUserIdOrderByCreatedAtDesc(Long userId);}
