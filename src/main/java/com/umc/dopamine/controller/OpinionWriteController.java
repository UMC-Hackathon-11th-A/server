package com.umc.dopamine.controller;

import com.umc.dopamine.dto.OpinionBodyRequest;
import com.umc.dopamine.dto.OpinionCreateResponse;
import com.umc.dopamine.global.response.ApiResponse;
import com.umc.dopamine.global.security.AuthMember;
import com.umc.dopamine.global.security.LoginMember;
import com.umc.dopamine.service.OpinionWriteService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Opinion", description = "의견 API")
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class OpinionWriteController {

    private final OpinionWriteService opinionWriteService;

    @Operation(summary = "의견 작성",
            description = "해당 재판에 투표한 회원이 의견(1~300자)을 작성한다. 작성자가 고른 선택지는 투표 기록에서 가져온다.")
    @PostMapping("/trials/{trialId}/opinions")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<OpinionCreateResponse> createOpinion(
            @LoginMember AuthMember loginMember,
            @PathVariable Long trialId,
            @RequestBody OpinionBodyRequest request) {
        return ApiResponse.created("의견이 등록되었습니다.",
                opinionWriteService.createOpinion(loginMember.memberId(), trialId, request));
    }
}
