package com.amilingo.platform.module.research.repository;
import com.amilingo.platform.module.research.entity.AcademicDecisionRecord;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
public interface AcademicDecisionRecordRepository extends JpaRepository<AcademicDecisionRecord,Long>{List<AcademicDecisionRecord> findByUserIdOrderByUpdatedAtDesc(Long userId);}
