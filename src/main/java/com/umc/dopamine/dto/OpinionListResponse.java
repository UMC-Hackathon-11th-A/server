package com.umc.dopamine.dto;

import java.util.List;

/**
 * 의견 목록 응답. 공통 페이징 필드에 필터 칩 건수(전체, 선택지별)를 더한다.
 * totalElements는 현재 필터를 적용한 건수이고, 칩 건수는 필터와 관계없이 재판 전체 기준이다.
 */
public record OpinionListResponse(
        List<OpinionListItem> content,
        int page,
        int size,
        long totalElements,
        boolean hasNext,
        long totalOpinionCount,
        List<OptionOpinionCount> optionOpinionCounts,
        List<DeletedParent> deletedParents
) {

    /** 현재 페이지의 답글에 연결된 삭제 원댓글의 표시 정보. */
    public record DeletedParent(Long opinionId, String message) {
    }

    /** 선택지 하나에 투표한 회원이 쓴 활성 의견 수(답글 포함). */
    public record OptionOpinionCount(Long optionId, long opinionCount) {
    }
}
