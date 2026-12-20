package com.umc.dopamine.controller;

import com.umc.dopamine.dto.ShortFeedResponse;
import com.umc.dopamine.dto.TrialCardResponse;
import com.umc.dopamine.global.response.ApiResponse;
import com.umc.dopamine.global.security.AuthMember;
import com.umc.dopamine.global.security.LoginMember;
import com.umc.dopamine.service.FeedService;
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
    private final FeedService feedService;

    @Operation(summary = "뜨거운 재판 조회",
            description = "최근 24시간 인기 점수순으로 재판 카드 배열을 반환한다. size는 기본 10개이며 1~20개를 요청할 수 있다. "
                    + "categoryId를 보내면 그 카테고리의 재판만 고른다.")
    @GetMapping("/hot")
    public ApiResponse<List<TrialCardResponse>> getHotTrials(
            @LoginMember AuthMember loginMember,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(name = "categoryId", required = false) Long categoryId) {
        return ApiResponse.ok(trialQueryService.getHotTrials(size, categoryId, loginMember.memberId()));
    }

    @Operation(summary = "숏폼 피드 조회",
            description = "아직 투표하지 않은 재판을 인기와 최신성을 반영한 순서로 최대 10장 반환한다. "
                    + "첫 페이지 조회에서 미투표 재판이 없으면 이미 투표한 재판을 같은 기준으로 조회한다. "
                    + "다음 페이지는 nextCursor로 연속 조회한다. 조회할 재판을 모두 소진하면 nextCursor는 null이다.")
    @GetMapping("/shorts")
    public ApiResponse<ShortFeedResponse> getShorts(
            @LoginMember AuthMember loginMember,
            @RequestParam(name = "categoryId", required = false) Long categoryId,
            @RequestParam(name = "cursor", required = false) String cursor) {
        return ApiResponse.ok(feedService.getShorts(loginMember.memberId(), categoryId, cursor));
    }
}
