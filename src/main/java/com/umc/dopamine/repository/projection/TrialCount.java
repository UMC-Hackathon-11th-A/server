package com.umc.dopamine.repository.projection;

/** 재판별 개수 집계 결과 */
public interface TrialCount {

    Long getTrialId();

    long getCount();
}
