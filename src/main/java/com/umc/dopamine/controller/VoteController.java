package com.umc.dopamine.controller;

import com.umc.dopamine.dto.VoteRequest;
import com.umc.dopamine.dto.VoteResponse;
import com.umc.dopamine.global.response.ApiResponse;
import com.umc.dopamine.global.security.AuthMember;
import com.umc.dopamine.global.security.LoginMember;
import com.umc.dopamine.service.VoteService;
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

@Tag(name = "Vote", description = "투표 API")
@RestController
@RequestMapping("/api/trials/{trialId}/votes")
@RequiredArgsConstructor
public class VoteController {

    private final VoteService voteService;

    @Operation(summary = "투표 제출", description = "재판당 한 번만 투표할 수 있으며, 제출 후 결과를 반환한다.")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<VoteResponse> createVote(
            @LoginMember AuthMember loginMember, @PathVariable Long trialId, @RequestBody(required = false) VoteRequest request) {
        return ApiResponse.created("투표가 완료되었습니다.",
                voteService.createVote(trialId, loginMember.memberId(), request));
    }
}
