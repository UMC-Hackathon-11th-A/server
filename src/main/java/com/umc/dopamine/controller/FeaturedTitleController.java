package com.umc.dopamine.controller;

import com.umc.dopamine.dto.FeaturedTitleRequest;
import com.umc.dopamine.dto.FeaturedTitleResponse;
import com.umc.dopamine.global.response.ApiResponse;
import com.umc.dopamine.global.security.AuthMember;
import com.umc.dopamine.global.security.LoginMember;
import com.umc.dopamine.service.FeaturedTitleService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Member", description = "회원 API")
@RestController
@RequestMapping("/api/members/me")
@RequiredArgsConstructor
public class FeaturedTitleController {
    private final FeaturedTitleService featuredTitleService;

    @Operation(summary = "대표 칭호 선택")
    @PutMapping("/featured-title")
    public ApiResponse<FeaturedTitleResponse> selectFeaturedTitle(
            @LoginMember AuthMember member, @RequestBody(required = false) FeaturedTitleRequest request) {
        return ApiResponse.ok("대표 칭호가 변경되었습니다.",
                featuredTitleService.selectFeaturedTitle(member.memberId(), request));
    }
}
