package com.umc.dopamine.repository.projection;

import java.time.LocalDateTime;

/**
 * 숏폼 순서를 정하는 데 필요한 재판 번호와 등록 시각이다.
 *
 * @author 최준혁
 */
public interface TrialFeedCandidate {

    Long getTrialId();

    LocalDateTime getCreatedAt();
}
