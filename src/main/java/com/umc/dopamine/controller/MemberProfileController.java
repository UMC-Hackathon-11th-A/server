package com.umc.dopamine.controller;

import com.umc.dopamine.dto.MemberInfoResponse;
import com.umc.dopamine.global.response.ApiResponse;
import com.umc.dopamine.global.security.AuthMember;
import com.umc.dopamine.global.security.LoginMember;
import com.umc.dopamine.service.MemberProfileService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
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

    @Operation(summary = "내 정보 조회", description = "로그인한 회원의 아이디, 닉네임, 대표 칭호를 조회한다. "
            + "별도의 경로·쿼리 파라미터나 요청 본문은 없으며 Bearer 액세스 토큰이 필요하다. "
            + "대표 칭호가 없으면 featuredTitle은 null이다.")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "내 정보 조회 성공",
                    content = @Content(mediaType = "application/json", examples = {
                            @ExampleObject(name = "대표 칭호 없음", value = """
                                    {"success":true,"code":"OK","message":"요청이 성공했습니다.","data":{"memberId":1,"loginId":"dopa01","nickname":"도파민러","featuredTitle":null}}"""),
                            @ExampleObject(name = "대표 칭호 있음", value = """
                                    {"success":true,"code":"OK","message":"요청이 성공했습니다.","data":{"memberId":1,"loginId":"dopa01","nickname":"도파민러","featuredTitle":{"titleId":3,"name":"첫 재판"}}}""")
                    })),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "로그인 필요 또는 유효하지 않은 토큰",
                    content = @Content(mediaType = "application/json", examples = @ExampleObject(value = """
                            {"success":false,"code":"UNAUTHORIZED","message":"로그인이 필요합니다.","data":null}""")))
    })
    @GetMapping
    public ApiResponse<MemberInfoResponse> getMemberInfo(@LoginMember AuthMember member) {
        return ApiResponse.ok(memberProfileService.getMemberInfo(member.memberId()));
    }

}
