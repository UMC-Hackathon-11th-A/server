package com.umc.dopamine.repository;

import com.umc.dopamine.entity.TrialOption;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TrialOptionRepository extends JpaRepository<TrialOption, Long> {

    // 특정 재판의 선택지를 표시 순서대로 조회한다.
    List<TrialOption> findByTrial_IdOrderByDisplayOrderAsc(Long trialId);

    boolean existsByIdAndTrial_Id(Long optionId, Long trialId);
}
