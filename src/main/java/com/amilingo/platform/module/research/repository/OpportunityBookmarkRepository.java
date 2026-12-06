package com.amilingo.platform.module.research.repository;
import com.amilingo.platform.module.research.entity.OpportunityBookmark;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;
public interface OpportunityBookmarkRepository extends JpaRepository<OpportunityBookmark,Long>{List<OpportunityBookmark> findByUserId(Long userId);Optional<OpportunityBookmark> findByUserIdAndProjectId(Long userId,Long projectId);}
