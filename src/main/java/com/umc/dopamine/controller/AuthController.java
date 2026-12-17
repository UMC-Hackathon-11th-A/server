package com.umc.dopamine.controller;

import com.umc.dopamine.dto.LoginRequest;
import com.umc.dopamine.dto.LoginResponse;
import com.umc.dopamine.dto.LoginResult;
import com.umc.dopamine.dto.RefreshResponse;
import com.umc.dopamine.dto.RefreshResult;
import com.umc.dopamine.dto.SignupRequest;
import com.umc.dopamine.dto.SignupResponse;
import com.umc.dopamine.global.config.AuthProperties;
import com.umc.dopamine.global.response.ApiResponse;
import com.umc.dopamine.global.security.AuthMember;
import com.umc.dopamine.global.security.LoginMember;
import com.umc.dopamine.service.AuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.headers.Header;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.time.Duration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 인증 API 의 HTTP 요청·응답 처리. 로그인 시 리프레시 토큰 쿠키를 붙이고, 로그아웃 시 지운다.
 * Swagger 응답 어노테이션은 공통 응답 클래스(ApiResponse)와 이름이 같아 전체 경로로 쓴다.
 */
@Tag(name = "Auth", description = "회원가입·로그인·로그아웃·토큰 재발급 API")
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private static final String SIGNUP_SUCCESS_MESSAGE = "가입이 완료되었습니다.";
    private static final String LOGOUT_SUCCESS_MESSAGE = "로그아웃되었습니다.";

    private final AuthService authService;
    private final AuthProperties authProperties;

    public AuthController(AuthService authService, AuthProperties authProperties) {
        this.authService = authService;
        this.authProperties = authProperties;
    }

    @Operation(
            summary = "회원가입",
            description = """
                    아이디·비밀번호·비밀번호 확인·닉네임으로 가입한다. 가입 후 자동 로그인은 하지 않는다.

                    검사 순서: 형식 → 비밀번호와 아이디 동일 여부 → 비밀번호 확인 일치 → 닉네임 금칙어 → 아이디·닉네임 중복
                    """
    )
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "201",
                    description = "가입 완료",
                    content = @Content(mediaType = "application/json", examples = @ExampleObject(name = "가입 완료", value = """
                            {"success":true,"code":"CREATED","message":"가입이 완료되었습니다.","data":{"memberId":1}}"""))
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "400",
                    description = "입력값 오류",
                    content = @Content(mediaType = "application/json", examples = {
                            @ExampleObject(name = "형식 오류", value = """
                                    {"success":false,"code":"INVALID_INPUT","message":"입력값을 확인해 주세요.","data":null}"""),
                            @ExampleObject(name = "비밀번호가 아이디와 같음", value = """
                                    {"success":false,"code":"PASSWORD_SAME_AS_LOGIN_ID","message":"비밀번호는 아이디와 달라야 합니다.","data":null}"""),
                            @ExampleObject(name = "비밀번호 확인 불일치", value = """
                                    {"success":false,"code":"PASSWORD_MISMATCH","message":"비밀번호 확인이 일치하지 않습니다.","data":null}"""),
                            @ExampleObject(name = "닉네임 금칙어", value = """
                                    {"success":false,"code":"NICKNAME_FORBIDDEN_WORD","message":"사용할 수 없는 닉네임입니다.","data":null}""")
                    })
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "409",
                    description = "아이디 또는 닉네임 중복",
                    content = @Content(mediaType = "application/json", examples = {
                            @ExampleObject(name = "아이디 중복", value = """
                                    {"success":false,"code":"LOGIN_ID_DUPLICATED","message":"이미 사용 중인 아이디입니다.","data":null}"""),
                            @ExampleObject(name = "닉네임 중복", value = """
                                    {"success":false,"code":"NICKNAME_DUPLICATED","message":"이미 사용 중인 닉네임입니다.","data":null}""")
                    })
            )
    })
    @PostMapping("/signup")
    public ResponseEntity<ApiResponse<SignupResponse>> signup(@RequestBody SignupRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.created(SIGNUP_SUCCESS_MESSAGE, authService.signup(request)));
    }

    @Operation(
            summary = "로그인",
            description = """
                    액세스 JWT(15분)는 본문으로, 리프레시 토큰(7일)은 HttpOnly `refreshToken` 쿠키로 발급한다.

                    5번 연속 실패하면 5번째는 401 로 응답하고, 그때부터 1분 동안은 비밀번호가 맞아도 429 로 응답한다.
                    """
    )
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "200",
                    description = "로그인 성공",
                    headers = @Header(
                            name = HttpHeaders.SET_COOKIE,
                            description = "리프레시 토큰 쿠키. 예: refreshToken=...; Path=/api/auth/refresh; Max-Age=604800; Secure; HttpOnly; SameSite=Lax",
                            schema = @Schema(type = "string")
                    ),
                    content = @Content(mediaType = "application/json", examples = @ExampleObject(name = "로그인 성공", value = """
                            {"success":true,"code":"OK","message":"요청이 성공했습니다.","data":{"accessToken":"eyJhbGciOiJIUzI1NiJ9...","tokenType":"Bearer","memberId":1,"nickname":"도파민러"}}"""))
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "400",
                    description = "아이디 또는 비밀번호 누락",
                    content = @Content(mediaType = "application/json", examples = @ExampleObject(name = "입력 누락", value = """
                            {"success":false,"code":"INVALID_INPUT","message":"아이디와 비밀번호를 입력해 주세요.","data":null}"""))
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "401",
                    description = "아이디 없음, 비밀번호 불일치 또는 탈퇴 회원",
                    content = @Content(mediaType = "application/json", examples = @ExampleObject(name = "로그인 실패", value = """
                            {"success":false,"code":"LOGIN_FAILED","message":"아이디 또는 비밀번호가 올바르지 않습니다.","data":null}"""))
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "429",
                    description = "5회 연속 실패로 1분간 잠김",
                    content = @Content(mediaType = "application/json", examples = @ExampleObject(name = "로그인 잠김", value = """
                            {"success":false,"code":"LOGIN_LOCKED","message":"로그인 시도가 너무 많습니다. 1분 후 다시 시도해 주세요.","data":null}"""))
            )
    })
    @PostMapping("/login")
    public ResponseEntity<ApiResponse<LoginResponse>> login(@RequestBody LoginRequest request) {
        LoginResult result = authService.login(request);
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, createRefreshTokenCookie(result.refreshToken()).toString())
                .body(ApiResponse.ok(result.response()));
    }

    @Operation(
            summary = "로그아웃",
            description = """
                    현재 로그인 세션만 폐기한다. 이 세션의 액세스 토큰과 리프레시 토큰은 즉시 무효가 되고,
                    같은 계정의 다른 기기 세션은 유지된다. 본문은 없다.

                    이미 로그아웃한 토큰으로 다시 호출하면 401 이다.
                    """
    )
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "200",
                    description = "로그아웃 완료",
                    headers = @Header(
                            name = HttpHeaders.SET_COOKIE,
                            description = "리프레시 토큰 쿠키 삭제. 예: refreshToken=; Path=/api/auth/refresh; Max-Age=0; Secure; HttpOnly; SameSite=Lax",
                            schema = @Schema(type = "string")
                    ),
                    content = @Content(mediaType = "application/json", examples = @ExampleObject(name = "로그아웃 완료", value = """
                            {"success":true,"code":"OK","message":"로그아웃되었습니다.","data":null}"""))
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "401",
                    description = "토큰 없음·형식 오류·위조·만료, 세션 없음·폐기됨, 탈퇴 회원",
                    content = @Content(mediaType = "application/json", examples = @ExampleObject(name = "인증 필요", value = """
                            {"success":false,"code":"UNAUTHORIZED","message":"로그인이 필요합니다.","data":null}"""))
            )
    })
    @PostMapping("/logout")
    public ResponseEntity<ApiResponse<Void>> logout(@LoginMember AuthMember loginMember) {
        authService.logout(loginMember);
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, expiredRefreshTokenCookie().toString())
                .body(ApiResponse.ok(LOGOUT_SUCCESS_MESSAGE, null));
    }

    @Operation(
            summary = "토큰 재발급",
            description = """
                    액세스 토큰 없이 `refreshToken` 쿠키만으로 새 액세스 토큰(15분)을 받는다. 본문은 없다.

                    리프레시 토큰도 새 값으로 바뀌며, 이전 리프레시 토큰은 바로 쓸 수 없게 된다.
                    세션 만료 시각(로그인 + 7일)은 늘어나지 않으므로 새 쿠키의 Max-Age 는 남은 시간이다.

                    Swagger UI 에서는 브라우저가 쿠키를 직접 붙이므로, 로그인 후 같은 브라우저에서 호출하면 된다.
                    """
    )
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "200",
                    description = "재발급 완료",
                    headers = @Header(
                            name = HttpHeaders.SET_COOKIE,
                            description = "새 리프레시 토큰 쿠키. 예: refreshToken=...; Path=/api/auth/refresh; Max-Age=(세션 만료까지 남은 초); Secure; HttpOnly; SameSite=Lax",
                            schema = @Schema(type = "string")
                    ),
                    content = @Content(mediaType = "application/json", examples = @ExampleObject(name = "재발급 완료", value = """
                            {"success":true,"code":"OK","message":"요청이 성공했습니다.","data":{"accessToken":"eyJhbGciOiJIUzI1NiJ9...","tokenType":"Bearer"}}"""))
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "401",
                    description = "쿠키 없음, 이미 교체된 이전 토큰, 세션 만료·로그아웃, 탈퇴 회원",
                    content = @Content(mediaType = "application/json", examples = @ExampleObject(name = "재로그인 필요", value = """
                            {"success":false,"code":"UNAUTHORIZED","message":"다시 로그인해 주세요.","data":null}"""))
            )
    })
    @PostMapping("/refresh")
    public ResponseEntity<ApiResponse<RefreshResponse>> refresh(
            @Parameter(in = ParameterIn.COOKIE, description = "로그인·재발급 때 받은 리프레시 토큰 (HttpOnly 쿠키)")
            @CookieValue(name = AuthProperties.RefreshCookie.DEFAULT_NAME, required = false) String refreshToken
    ) {
        RefreshResult result = authService.refresh(refreshToken);
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE,
                        refreshTokenCookie(result.refreshToken(), result.refreshTokenMaxAge()).toString())
                .body(ApiResponse.ok(result.response()));
    }

    // 쿠키 속성은 application.yaml 의 auth.refresh-cookie.* 로 바꿀 수 있다.
    private ResponseCookie createRefreshTokenCookie(String refreshToken) {
        return refreshTokenCookie(refreshToken, authProperties.refreshSessionValidity());
    }

    // 브라우저가 쿠키를 지우도록 같은 이름·경로·속성에 빈 값과 Max-Age=0 을 보낸다.
    private ResponseCookie expiredRefreshTokenCookie() {
        return refreshTokenCookie("", Duration.ZERO);
    }

    private ResponseCookie refreshTokenCookie(String value, Duration maxAge) {
        AuthProperties.RefreshCookie cookie = authProperties.refreshCookie();
        return ResponseCookie.from(cookie.name(), value)
                .httpOnly(true)
                .secure(cookie.secure())
                .sameSite(cookie.sameSite())
                .path(cookie.path())
                .maxAge(maxAge)
                .build();
    }
}
