package com.amilingo.platform.module.user.repository;

import com.amilingo.platform.module.user.entity.user.UserStat;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserStatRepository extends JpaRepository<UserStat, Long> {
}
