package com.umc.dopamine.repository;

import com.umc.dopamine.entity.Trial;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TrialRepository extends JpaRepository<Trial, Long> {
}
