package com.umc.dopamine.controller;

import com.umc.dopamine.dto.MyOpinionItem;
import com.umc.dopamine.global.response.ApiResponse;
import com.umc.dopamine.global.response.PageResponse;
import com.umc.dopamine.global.security.AuthMember;
import com.umc.dopamine.global.security.LoginMember;
import com.umc.dopamine.service.OpinionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 마이페이지에서 현재 회원이 작성한 의견을 조회한다.
 *
 * @author 최준혁
 */
@Tag(name = "Member", description = "회원 API")
@RestController
@RequestMapping("/api/members/me")
@RequiredArgsConstructor
public class MemberOpinionController {

    private final OpinionService opinionService;

    @Operation(summary = "내가 쓴 의견 목록 조회",
            description = "내가 작성한 활성 의견을 최신순으로 조회한다. page는 0부터 시작하고 size는 1~50이다.")
    @GetMapping("/opinions")
    public ApiResponse<PageResponse<MyOpinionItem>> getMyOpinions(
            @LoginMember AuthMember loginMember,
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "20") int size) {
        return ApiResponse.ok(opinionService.getMyOpinions(loginMember.memberId(), page, size));
    }
}
