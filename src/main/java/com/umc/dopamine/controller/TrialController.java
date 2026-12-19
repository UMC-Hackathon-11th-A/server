package com.umc.dopamine.controller;

import com.umc.dopamine.dto.TrialCardResponse;
import com.umc.dopamine.dto.TrialCreateRequest;
import com.umc.dopamine.dto.TrialCreateResponse;
import com.umc.dopamine.dto.TrialDetailResponse;
import com.umc.dopamine.global.exception.BusinessException;
import com.umc.dopamine.global.exception.ErrorCode;
import com.umc.dopamine.global.response.ApiResponse;
import com.umc.dopamine.global.response.PageResponse;
import com.umc.dopamine.global.security.AuthMember;
import com.umc.dopamine.global.security.LoginMember;
import com.umc.dopamine.service.TrialQueryService;
import com.umc.dopamine.service.TrialService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Trial", description = "재판 API")
@RestController
@RequestMapping("/api/trials")
@RequiredArgsConstructor
public class TrialController {

    private final TrialService trialService;
    private final TrialQueryService trialQueryService;

    @Operation(summary = "재판 작성", description = "카테고리, 제목, 본문, 이름이 서로 다른 선택지 2개로 재판을 등록한다.")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<TrialCreateResponse> createTrial(
            @LoginMember AuthMember loginMember, @RequestBody TrialCreateRequest request) {
        TrialCreateResponse response = trialService.createTrial(loginMember.memberId(), request);
        return ApiResponse.created("재판이 등록되었습니다.", response);
    }

    @Operation(summary = "재판 목록 조회·검색",
            description = "keyword가 없으면 카테고리별 목록(categoryId 필수, sort는 popular(기본)/latest)을, "
                    + "keyword가 있으면 제목 검색(sort는 popular(기본)/latest, categoryId는 선택)을 반환한다.")
    @GetMapping
    public ApiResponse<PageResponse<TrialCardResponse>> getTrials(
            @LoginMember AuthMember loginMember,
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String sort,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        if (keyword != null) {
            return ApiResponse.ok(trialQueryService.searchTrials(
                    keyword, categoryId, sort, page, size, loginMember.memberId()));
        }
        if (categoryId == null) {
            throw new BusinessException(ErrorCode.INVALID_INPUT, "categoryId 또는 keyword가 필요합니다.");
        }
        return ApiResponse.ok(trialQueryService.getTrialsByCategory(
                categoryId, sort, page, size, loginMember.memberId()));
    }

    @Operation(summary = "재판 상세 조회", description = "투표 전에는 선택지별 득표 수와 득표율을 공개하지 않는다.")
    @GetMapping("/{trialId}")
    public ApiResponse<TrialDetailResponse> getTrialDetail(
            @LoginMember AuthMember loginMember, @PathVariable Long trialId) {
        return ApiResponse.ok(trialQueryService.getTrialDetail(trialId, loginMember.memberId()));
    }

    /**
     * 다음 숏폼 카드를 준비할 때 조회수 집계 없이 재판을 읽는다.
     *
     * @author 최준혁
     */
    @Operation(summary = "재판 미리보기",
            description = "조회수를 올리지 않는다. 투표 전에는 선택지별 득표 수와 득표율을 공개하지 않는다.")
    @GetMapping("/{trialId}/preview")
    public ApiResponse<TrialDetailResponse> previewTrial(
            @LoginMember AuthMember loginMember, @PathVariable Long trialId) {
        return ApiResponse.ok(trialQueryService.readTrialDetail(trialId, loginMember.memberId()));
    }
}
