package com.umc.dopamine.controller;

import com.umc.dopamine.dto.MemberStatsResponse;
import com.umc.dopamine.global.response.ApiResponse;
import com.umc.dopamine.global.security.AuthMember;
import com.umc.dopamine.global.security.LoginMember;
import com.umc.dopamine.service.MemberStatsService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 로그인한 회원의 마이페이지 활동 요약을 조회한다.
 *
 * @author 최준혁
 */
@RestController
@Tag(name = "Member", description = "회원 API")
@RequestMapping("/api/members/me")
@RequiredArgsConstructor
public class MemberStatsController {

    private final MemberStatsService memberStatsService;

    @Operation(summary = "내 활동 요약 조회",
            description = "내가 쓴 재판·의견, 받은 활성 좋아요 수와 레벨·계급을 조회한다.")
    @GetMapping("/stats")
    public ApiResponse<MemberStatsResponse> getStats(@LoginMember AuthMember loginMember) {
        return ApiResponse.ok(memberStatsService.getStats(loginMember.memberId()));
    }
}
