package com.umc.dopamine.repository.projection;

/** 재판의 선택지별 득표 수 */
public interface OptionVoteCount {

    Long getTrialId();

    Long getOptionId();

    long getCount();
}
