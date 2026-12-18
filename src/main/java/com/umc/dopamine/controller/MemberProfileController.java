package com.umc.dopamine.controller;

import com.umc.dopamine.dto.MemberInfoResponse;
import com.umc.dopamine.global.response.ApiResponse;
import com.umc.dopamine.global.security.AuthMember;
import com.umc.dopamine.global.security.LoginMember;
import com.umc.dopamine.service.MemberProfileService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Member", description = "회원 API")
@RestController
@RequestMapping("/api/members/me")
@RequiredArgsConstructor
public class MemberProfileController {
    private final MemberProfileService memberProfileService;

    @Operation(summary = "내 정보 조회")
    @GetMapping
    public ApiResponse<MemberInfoResponse> getMemberInfo(@LoginMember AuthMember member) {
        return ApiResponse.ok(memberProfileService.getMemberInfo(member.memberId()));
    }

}
