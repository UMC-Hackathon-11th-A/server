package com.umc.dopamine.controller;

import com.umc.dopamine.dto.TrialCardResponse;
import com.umc.dopamine.global.response.ApiResponse;
import com.umc.dopamine.global.security.AuthMember;
import com.umc.dopamine.global.security.LoginMember;
import com.umc.dopamine.service.TrialQueryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 재판 피드의 요청을 처리한다.
 *
 * @author 최준혁
 */
@Tag(name = "Feed", description = "피드 API")
@RestController
@RequestMapping("/api/feeds")
@RequiredArgsConstructor
public class FeedController {

    private final TrialQueryService trialQueryService;

    @Operation(summary = "뜨거운 재판 조회",
            description = "최근 24시간 인기 점수순으로 재판 카드 배열을 반환한다. size는 기본 10개이며 1~20개를 요청할 수 있다.")
    @GetMapping("/hot")
    public ApiResponse<List<TrialCardResponse>> getHotTrials(
            @LoginMember AuthMember loginMember, @RequestParam(defaultValue = "10") int size) {
        return ApiResponse.ok(trialQueryService.getHotTrials(size, loginMember.memberId()));
    }
}
