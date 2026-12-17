package com.umc.dopamine.controller;

import com.umc.dopamine.dto.LikedOpinionResponse;
import com.umc.dopamine.global.response.ApiResponse;
import com.umc.dopamine.global.security.AuthMember;
import com.umc.dopamine.global.security.LoginMember;
import com.umc.dopamine.service.LikedOpinionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 현재 회원이 좋아요한 의견을 조회한다.
 *
 * @author 최준혁
 */
@Tag(name = "Member", description = "회원 API")
@RestController
@RequestMapping("/api/members/me")
public class LikedOpinionController {

    private final LikedOpinionService likedOpinionService;

    public LikedOpinionController(LikedOpinionService likedOpinionService) {
        this.likedOpinionService = likedOpinionService;
    }

    @Operation(summary = "좋아요한 의견 목록 조회", description = "취소한 좋아요와 삭제된 의견을 제외하고 좋아요한 시각의 최신순으로 조회합니다.")
    @GetMapping("/liked-opinions")
    public ApiResponse<LikedOpinionResponse> getLikedOpinions(
            @LoginMember AuthMember loginMember,
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "20") int size
    ) {
        return ApiResponse.ok(likedOpinionService.getLikedOpinions(loginMember.memberId(), page, size));
    }
}
