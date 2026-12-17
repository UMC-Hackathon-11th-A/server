package com.umc.dopamine.controller;

import com.umc.dopamine.dto.TrialCardResponse;
import com.umc.dopamine.global.exception.BusinessException;
import com.umc.dopamine.global.exception.ErrorCode;
import com.umc.dopamine.global.response.ApiResponse;
import com.umc.dopamine.global.response.PageResponse;
import com.umc.dopamine.global.security.AuthMember;
import com.umc.dopamine.global.security.LoginMember;
import com.umc.dopamine.service.TrialQueryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Trial", description = "재판 API")
@RestController
@RequestMapping("/api/trials")
@RequiredArgsConstructor
public class TrialController {

    private final TrialQueryService trialQueryService;

    @Operation(summary = "카테고리별 재판 목록 조회",
            description = "카테고리의 재판 카드를 정렬해서 반환한다. sort는 popular(인기순, 기본), latest(최신순).")
    @GetMapping
    public ApiResponse<PageResponse<TrialCardResponse>> getTrials(
            @LoginMember AuthMember loginMember,
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) String sort,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        if (categoryId == null) {
            throw new BusinessException(ErrorCode.INVALID_INPUT, "categoryId 또는 keyword가 필요합니다.");
        }
        return ApiResponse.ok(trialQueryService.getTrialsByCategory(
                categoryId, sort, page, size, loginMember.memberId()));
    }
}
