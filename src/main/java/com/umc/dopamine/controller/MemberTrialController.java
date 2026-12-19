package com.umc.dopamine.controller;

import com.umc.dopamine.dto.TrialCardResponse;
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

/**
 * 마이페이지에서 현재 회원이 작성한 재판을 조회한다.
 *
 * @author 최준혁
 */
@Tag(name = "Member", description = "회원 API")
@RestController
@RequestMapping("/api/members/me")
@RequiredArgsConstructor
public class MemberTrialController {

    private final TrialQueryService trialQueryService;

    @Operation(summary = "내가 쓴 재판 목록 조회",
            description = "내가 작성한 재판을 최신순으로 조회한다. page는 0부터 시작하고 size는 1~50이다.")
    @GetMapping("/trials")
    public ApiResponse<PageResponse<TrialCardResponse>> getMyTrials(
            @LoginMember AuthMember loginMember,
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "20") int size) {
        return ApiResponse.ok(trialQueryService.getMyTrials(loginMember.memberId(), page, size));
    }

    @Operation(summary = "내 투표 목록 조회",
            description = "현재 회원이 투표한 재판을 투표 시각 최신순으로 조회한다. page는 0부터 시작하고 size는 1~50이다.")
    @GetMapping("/votes")
    public ApiResponse<PageResponse<TrialCardResponse>> getMyVotedTrials(
            @LoginMember AuthMember loginMember,
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "20") int size) {
        return ApiResponse.ok(trialQueryService.getMyVotedTrials(loginMember.memberId(), page, size));
    }
}
