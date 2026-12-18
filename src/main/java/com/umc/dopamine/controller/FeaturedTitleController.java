package com.umc.dopamine.controller;

import com.umc.dopamine.dto.FeaturedTitleRequest;
import com.umc.dopamine.dto.FeaturedTitleResponse;
import com.umc.dopamine.global.response.ApiResponse;
import com.umc.dopamine.global.security.AuthMember;
import com.umc.dopamine.global.security.LoginMember;
import com.umc.dopamine.service.FeaturedTitleService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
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

    @Operation(summary = "대표 칭호 선택", description = "Bearer 액세스 토큰으로 로그인한 회원이 획득한 칭호를 "
            + "요청 본문의 titleId로 선택한다. 칭호 목록은 GET /api/members/me/titles에서 확인하며, "
            + "새 칭호를 선택하면 기존 대표 칭호를 대체한다. 별도의 경로·쿼리 파라미터는 없다.")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "대표 칭호 선택 성공",
                    content = @Content(mediaType = "application/json", examples = @ExampleObject(value = """
                            {"success":true,"code":"OK","message":"대표 칭호가 변경되었습니다.","data":{"titleId":3,"name":"첫 재판"}}"""))),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "titleId 누락",
                    content = @Content(mediaType = "application/json", examples = @ExampleObject(value = """
                            {"success":false,"code":"INVALID_INPUT","message":"titleId를 입력해 주세요.","data":null}"""))),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "로그인 필요 또는 유효하지 않은 토큰",
                    content = @Content(mediaType = "application/json", examples = @ExampleObject(value = """
                            {"success":false,"code":"UNAUTHORIZED","message":"로그인이 필요합니다.","data":null}"""))),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "획득하지 않은 칭호",
                    content = @Content(mediaType = "application/json", examples = @ExampleObject(value = """
                            {"success":false,"code":"TITLE_NOT_EARNED","message":"획득하지 않은 칭호입니다.","data":null}"""))),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "존재하지 않는 칭호",
                    content = @Content(mediaType = "application/json", examples = @ExampleObject(value = """
                            {"success":false,"code":"TITLE_NOT_FOUND","message":"칭호를 찾을 수 없습니다.","data":null}""")))
    })
    @io.swagger.v3.oas.annotations.parameters.RequestBody(description = "획득한 칭호의 ID", required = true,
            content = @Content(mediaType = "application/json", schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = FeaturedTitleRequest.class),
                    examples = @ExampleObject(value = "{\"titleId\":3}")))
    @PutMapping("/featured-title")
    public ApiResponse<FeaturedTitleResponse> selectFeaturedTitle(
            @LoginMember AuthMember member, @RequestBody(required = false) FeaturedTitleRequest request) {
        return ApiResponse.ok("대표 칭호가 변경되었습니다.",
                featuredTitleService.selectFeaturedTitle(member.memberId(), request));
    }
}
