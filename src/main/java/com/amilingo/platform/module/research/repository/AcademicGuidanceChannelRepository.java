package com.amilingo.platform.module.research.repository;
import com.amilingo.platform.module.research.entity.AcademicGuidanceChannel;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
public interface AcademicGuidanceChannelRepository extends JpaRepository<AcademicGuidanceChannel,Long>{List<AcademicGuidanceChannel> findByOwnerUserIdOrderByUpdatedAtDesc(Long userId);}
