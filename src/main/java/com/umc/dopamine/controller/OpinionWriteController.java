package com.umc.dopamine.controller;

import com.umc.dopamine.dto.OpinionBodyRequest;
import com.umc.dopamine.dto.OpinionCreateRequest;
import com.umc.dopamine.dto.OpinionCreateResponse;
import com.umc.dopamine.dto.OpinionUpdateResponse;
import com.umc.dopamine.global.response.ApiResponse;
import com.umc.dopamine.global.security.AuthMember;
import com.umc.dopamine.global.security.LoginMember;
import com.umc.dopamine.service.OpinionWriteService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PatchMapping;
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
            description = "해당 재판에 투표한 회원이 의견(1~300자)을 작성한다. 작성자가 고른 선택지는 투표 기록에서 가져온다. "
                    + "parentOpinionId에 같은 재판의 원댓글 번호를 넣으면 답글이 된다. 답글에는 답글을 달 수 없다.")
    @PostMapping("/trials/{trialId}/opinions")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<OpinionCreateResponse> createOpinion(
            @LoginMember AuthMember loginMember,
            @PathVariable Long trialId,
            @RequestBody OpinionCreateRequest request) {
        return ApiResponse.created("의견이 등록되었습니다.",
                opinionWriteService.createOpinion(loginMember.memberId(), trialId, request));
    }

    @Operation(summary = "의견 수정",
            description = "본인이 쓴 의견의 본문(1~300자)을 수정한다. 수정하면 수정 시각(editedAt)이 기록된다.")
    @PatchMapping("/opinions/{opinionId}")
    public ApiResponse<OpinionUpdateResponse> updateOpinion(
            @LoginMember AuthMember loginMember,
            @PathVariable Long opinionId,
            @RequestBody OpinionBodyRequest request) {
        return ApiResponse.ok("의견이 수정되었습니다.",
                opinionWriteService.updateOpinion(loginMember.memberId(), opinionId, request));
    }
}
