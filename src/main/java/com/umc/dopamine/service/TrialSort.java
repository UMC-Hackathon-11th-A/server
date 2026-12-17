package com.umc.dopamine.service;

import com.umc.dopamine.global.exception.BusinessException;
import com.umc.dopamine.global.exception.ErrorCode;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** 재판 목록 정렬 기준. 박빙순은 팀 결정(12/17)으로 제공하지 않는다. */
@Getter
@RequiredArgsConstructor
public enum TrialSort {
    POPULAR("popular"),
    LATEST("latest");

    private final String value;

    /** 값이 없으면 기본값인 인기순을 돌려준다. */
    public static TrialSort from(String value) {
        if (value == null) {
            return POPULAR;
        }
        for (TrialSort sort : values()) {
            if (sort.value.equals(value)) {
                return sort;
            }
        }
        throw new BusinessException(ErrorCode.INVALID_SORT);
    }
}
