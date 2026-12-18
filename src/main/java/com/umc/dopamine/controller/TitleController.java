package com.umc.dopamine.controller;

import com.umc.dopamine.dto.TitleListResponse;
import com.umc.dopamine.global.response.ApiResponse;
import com.umc.dopamine.global.security.AuthMember;
import com.umc.dopamine.global.security.LoginMember;
import com.umc.dopamine.service.TitleService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 마이페이지의 칭호 목록 조회 요청을 처리한다.
 *
 * @author 최준혁
 */
@RestController
@Tag(name = "Member", description = "회원 API")
@RequestMapping("/api/members/me")
@RequiredArgsConstructor
public class TitleController {

    private final TitleService titleService;

    @Operation(summary = "칭호 목록 조회",
            description = "전체 칭호와 내 획득 여부·획득 시각·대표 칭호 번호를 조회한다.")
    @GetMapping("/titles")
    public ApiResponse<TitleListResponse> getTitles(@LoginMember AuthMember loginMember) {
        return ApiResponse.ok(titleService.getTitles(loginMember.memberId()));
    }
}
