package com.amilingo.platform.module.research.repository;
import com.amilingo.platform.module.research.entity.ResearchReminder;
import org.springframework.data.jpa.repository.JpaRepository;
import java.time.LocalDateTime;
import java.util.List;
public interface ResearchReminderRepository extends JpaRepository<ResearchReminder, Long> {
    List<ResearchReminder> findByUserIdAndDismissedAtIsNullAndRemindAtLessThanEqualOrderByRemindAtAsc(Long userId, LocalDateTime now);
}
