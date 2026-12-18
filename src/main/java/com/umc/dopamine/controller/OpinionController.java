package com.umc.dopamine.controller;

import com.umc.dopamine.dto.OpinionLikeResponse;
import com.umc.dopamine.dto.OpinionListResponse;
import com.umc.dopamine.global.response.ApiResponse;
import com.umc.dopamine.global.security.AuthMember;
import com.umc.dopamine.global.security.LoginMember;
import com.umc.dopamine.service.OpinionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Opinion")
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class OpinionController {

    private final OpinionService opinionService;

    @Operation(summary = "의견 좋아요 등록")
    @PutMapping("/opinions/{opinionId}/like")
    public ApiResponse<OpinionLikeResponse> likeOpinion(
            @LoginMember AuthMember loginMember, @PathVariable Long opinionId) {
        return ApiResponse.ok(opinionService.likeOpinion(loginMember.memberId(), opinionId));
    }

    @Operation(summary = "의견 좋아요 취소")
    @DeleteMapping("/opinions/{opinionId}/like")
    public ApiResponse<OpinionLikeResponse> cancelOpinionLike(
            @LoginMember AuthMember loginMember, @PathVariable Long opinionId) {
        return ApiResponse.ok(opinionService.cancelOpinionLike(loginMember.memberId(), opinionId));
    }

    @Operation(summary = "의견 삭제", description = "작성자 본인이 작성한 의견을 삭제합니다.")
    @DeleteMapping("/opinions/{opinionId}")
    public ApiResponse<Void> deleteOpinion(@LoginMember AuthMember loginMember, @PathVariable Long opinionId) {
        opinionService.deleteOpinion(loginMember.memberId(), opinionId);
        return ApiResponse.ok("의견이 삭제되었습니다.", null);
    }

    @Operation(summary = "의견 목록 조회", description = "해당 재판에 투표한 회원이 원댓글과 답글을 선택지별로 필터링하고 정렬해 조회합니다. "
            + "parentOpinionId를 보내면 그 원댓글의 답글만 조회합니다. 필터 칩용 전체·선택지별 의견 수를 함께 내려줍니다.")
    @GetMapping("/trials/{trialId}/opinions")
    public ApiResponse<OpinionListResponse> getOpinions(
            @LoginMember AuthMember loginMember,
            @PathVariable Long trialId,
            @RequestParam(name = "sort", defaultValue = "recommended") String sort,
            @RequestParam(name = "optionId", required = false) Long optionId,
            @RequestParam(name = "parentOpinionId", required = false) Long parentOpinionId,
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "20") int size) {
        return ApiResponse.ok(opinionService.getOpinions(
                loginMember.memberId(), trialId, sort, optionId, parentOpinionId, page, size));
    }
}
