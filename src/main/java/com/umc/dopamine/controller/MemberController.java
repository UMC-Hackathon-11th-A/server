package com.umc.dopamine.controller;

import com.umc.dopamine.dto.AvailabilityResponse;
import com.umc.dopamine.dto.NicknameUpdateRequest;
import com.umc.dopamine.dto.NicknameUpdateResponse;
import com.umc.dopamine.global.response.ApiResponse;
import com.umc.dopamine.global.security.AuthMember;
import com.umc.dopamine.global.security.LoginMember;
import com.umc.dopamine.global.security.RefreshTokenCookieFactory;
import com.umc.dopamine.service.MemberService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.headers.Header;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 회원 API 의 HTTP 요청·응답 처리(중복 확인, 탈퇴). 검증과 처리는 MemberService 에 맡긴다.
 * Swagger 응답 어노테이션은 공통 응답 클래스(ApiResponse)와 이름이 같아 전체 경로로 쓴다.
 */
@Tag(name = "Member", description = "회원 API")
@RestController
@RequestMapping("/api/members")
public class MemberController {

    private static final String WITHDRAW_SUCCESS_MESSAGE = "탈퇴가 완료되었습니다.";

    private final MemberService memberService;
    private final RefreshTokenCookieFactory refreshTokenCookieFactory;

    public MemberController(MemberService memberService, RefreshTokenCookieFactory refreshTokenCookieFactory) {
        this.memberService = memberService;
        this.refreshTokenCookieFactory = refreshTokenCookieFactory;
    }

    @Operation(
            summary = "아이디 또는 닉네임 중복 확인",
            description = """
                    아이디 중복 확인과 닉네임 중복 확인이 같은 경로를 쓴다. 파라미터는 둘 중 하나만 보낸다.

                    - 아이디 확인: `GET /api/members/availability?loginId=dopa01`
                    - 닉네임 확인: `GET /api/members/availability?nickname=도파민러`

                    둘 다 없거나 둘 다 보내면 400 INVALID_INPUT 이다.
                    이미 사용 중이어도 오류가 아니라 200 과 `available=false` 로 응답한다.
                    """
    )
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "200",
                    description = "확인 완료 (사용 가능 여부는 available 로 판단)",
                    content = @Content(mediaType = "application/json", examples = {
                            @ExampleObject(name = "사용 가능", value = """
                                    {"success":true,"code":"OK","message":"요청이 성공했습니다.","data":{"available":true}}"""),
                            @ExampleObject(name = "이미 사용 중", value = """
                                    {"success":true,"code":"OK","message":"요청이 성공했습니다.","data":{"available":false}}""")
                    })
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "400",
                    description = "파라미터 누락·중복, 형식 오류, 금칙어",
                    content = @Content(mediaType = "application/json", examples = {
                            @ExampleObject(name = "파라미터 없음 또는 둘 다 보냄", value = """
                                    {"success":false,"code":"INVALID_INPUT","message":"입력값을 확인해 주세요.","data":null}"""),
                            @ExampleObject(name = "아이디 형식 오류", value = """
                                    {"success":false,"code":"INVALID_INPUT","message":"아이디는 영문 소문자와 숫자 4~8자여야 합니다.","data":null}"""),
                            @ExampleObject(name = "닉네임 형식 오류", value = """
                                    {"success":false,"code":"INVALID_INPUT","message":"닉네임은 한글·영문·숫자 2~10자여야 합니다.","data":null}"""),
                            @ExampleObject(name = "닉네임 금칙어", value = """
                                    {"success":false,"code":"NICKNAME_FORBIDDEN_WORD","message":"사용할 수 없는 닉네임입니다.","data":null}""")
                    })
            )
    })
    @GetMapping("/availability")
    public ApiResponse<AvailabilityResponse> checkAvailability(
            @Parameter(description = "아이디 확인 시 사용 (예: dopa01). 영문 소문자와 숫자 4~8자")
            @RequestParam(required = false) String loginId,
            @Parameter(description = "닉네임 확인 시 사용 (예: 도파민러). 한글·영문·숫자 2~10자")
            @RequestParam(required = false) String nickname
    ) {
        return ApiResponse.ok(memberService.checkAvailability(loginId, nickname));
    }

    @Operation(summary = "닉네임 변경", description = "현재 닉네임과 같으면 유지하고, 다른 값은 가입과 같은 규칙으로 검증한다.")
    @PatchMapping("/me")
    public ApiResponse<NicknameUpdateResponse> updateNickname(
            @LoginMember AuthMember loginMember, @RequestBody(required = false) NicknameUpdateRequest request) {
        return ApiResponse.ok("닉네임이 변경되었습니다.",
                memberService.updateNickname(loginMember.memberId(), request));
    }

    @Operation(
            summary = "회원 탈퇴",
            description = """
                    탈퇴 시각을 기록하고 이 회원의 모든 로그인 세션을 폐기한다. 본문은 없다.
                    모든 기기의 액세스 토큰과 리프레시 토큰이 바로 무효가 되고, 탈퇴한 계정으로는 다시 로그인할 수 없다.

                    작성한 재판·투표·의견·좋아요 기록은 지우지 않는다.
                    탈퇴 후에도 같은 아이디·닉네임으로 다시 가입할 수 없다.
                    """
    )
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "200",
                    description = "탈퇴 완료",
                    headers = @Header(
                            name = HttpHeaders.SET_COOKIE,
                            description = "리프레시 토큰 쿠키 삭제. 예: refreshToken=; Path=/api/auth/refresh; Max-Age=0; Secure; HttpOnly; SameSite=Lax",
                            schema = @Schema(type = "string")
                    ),
                    content = @Content(mediaType = "application/json", examples = @ExampleObject(name = "탈퇴 완료", value = """
                            {"success":true,"code":"OK","message":"탈퇴가 완료되었습니다.","data":null}"""))
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "401",
                    description = "토큰 없음·유효하지 않음, 이미 탈퇴한 회원",
                    content = @Content(mediaType = "application/json", examples = @ExampleObject(name = "인증 필요", value = """
                            {"success":false,"code":"UNAUTHORIZED","message":"로그인이 필요합니다.","data":null}"""))
            )
    })
    @DeleteMapping("/me")
    public ResponseEntity<ApiResponse<Void>> withdraw(@LoginMember AuthMember loginMember) {
        memberService.withdraw(loginMember);
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, refreshTokenCookieFactory.expire().toString())
                .body(ApiResponse.ok(WITHDRAW_SUCCESS_MESSAGE, null));
    }
}
