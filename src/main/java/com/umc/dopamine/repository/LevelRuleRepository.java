package com.umc.dopamine.repository;

import com.umc.dopamine.entity.LevelRule;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LevelRuleRepository extends JpaRepository<LevelRule, Integer> {

    List<LevelRule> findAllByOrderByMinLikesAsc();
}
