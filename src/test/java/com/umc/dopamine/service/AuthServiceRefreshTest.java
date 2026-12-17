package com.umc.dopamine.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.umc.dopamine.dto.RefreshResult;
import com.umc.dopamine.entity.AuthSession;
import com.umc.dopamine.entity.Member;
import com.umc.dopamine.global.config.AuthProperties;
import com.umc.dopamine.global.config.NicknamePolicyProperties;
import com.umc.dopamine.global.exception.BusinessException;
import com.umc.dopamine.global.exception.ErrorCode;
import com.umc.dopamine.global.security.JwtTokenProvider;
import com.umc.dopamine.global.security.RefreshTokenGenerator;
import com.umc.dopamine.repository.AuthSessionRepository;
import com.umc.dopamine.repository.MemberRepository;
import com.umc.dopamine.support.MutableClock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

/**
 * AuthService 토큰 재발급 단위 테스트: 토큰 교체, 만료 시각 고정, 실패 사유별 401.
 */
class AuthServiceRefreshTest {

    private static final String SESSION_ID = "11111111-2222-3333-4444-555555555555";
    private static final String OLD_TOKEN = "old-refresh-token";

    private final MutableClock clock = new MutableClock(Instant.parse("2026-12-17T01:00:00Z"), ZoneId.of("Asia/Seoul"));
    private final RefreshTokenGenerator refreshTokenGenerator = new RefreshTokenGenerator();
    private AuthSessionRepository authSessionRepository;
    private JwtTokenProvider jwtTokenProvider;
    private AuthService authService;

    private LocalDateTime loginAt;
    private Member member;
    private AuthSession session;

    @BeforeEach
    void setUp() {
        authSessionRepository = mock(AuthSessionRepository.class);
        jwtTokenProvider = mock(JwtTokenProvider.class);
        when(jwtTokenProvider.createAccessToken(any(), anyString())).thenReturn("new-access-token");
        authService = new AuthService(
                mock(MemberRepository.class),
                authSessionRepository,
                new MemberValidator(new NicknamePolicyProperties(List.of("관리자"))),
                new BCryptPasswordEncoder(),
                jwtTokenProvider,
                refreshTokenGenerator,
                new AuthProperties(null, null, 0, null, null),
                clock
        );

        loginAt = LocalDateTime.now(clock);
        member = Member.create("dopa01", "hash", "도파민러", loginAt);
        ReflectionTestUtils.setField(member, "id", 7L);
        session = AuthSession.create(SESSION_ID, member, refreshTokenGenerator.hash(OLD_TOKEN),
                loginAt, loginAt.plusDays(7));
        when(authSessionRepository.findWithMemberByRefreshTokenHash(hashOf(OLD_TOKEN)))
                .thenReturn(Optional.of(session));
        when(authSessionRepository.rotateRefreshToken(eq(SESSION_ID), hashOf(OLD_TOKEN), any(), any()))
                .thenReturn(1);
    }

    @Test
    void refreshRotatesTokenAndKeepsSessionExpiry() {
        clock.advance(Duration.ofDays(1));

        RefreshResult result = authService.refresh(OLD_TOKEN);

        assertThat(result.response().accessToken()).isEqualTo("new-access-token");
        assertThat(result.response().tokenType()).isEqualTo("Bearer");
        assertThat(result.refreshToken()).isNotEqualTo(OLD_TOKEN).hasSize(43); // 32바이트 base64url
        // 쿠키 수명은 남은 6일이고, 세션 만료 시각은 그대로다.
        assertThat(result.refreshTokenMaxAge()).isEqualTo(Duration.ofDays(6));
        assertThat(session.getExpiresAt()).isEqualTo(loginAt.plusDays(7));
        // 같은 세션 ID 로 액세스 토큰을 발급한다.
        verify(jwtTokenProvider).createAccessToken(7L, SESSION_ID);

        ArgumentCaptor<byte[]> newHash = ArgumentCaptor.forClass(byte[].class);
        verify(authSessionRepository).rotateRefreshToken(eq(SESSION_ID), hashOf(OLD_TOKEN), newHash.capture(),
                eq(LocalDateTime.now(clock)));
        assertThat(newHash.getValue()).isEqualTo(refreshTokenGenerator.hash(result.refreshToken())).hasSize(32);
    }

    @Test
    void missingCookieIsRejected() {
        assertRejected(null);
        assertRejected("");
        assertRejected("  ");
    }

    @Test
    void unknownOrAlreadyRotatedTokenIsRejected() {
        assertRejected("rotated-or-unknown-token");
    }

    @Test
    void revokedSessionIsRejected() {
        session.revoke(loginAt);

        assertRejected(OLD_TOKEN);
    }

    @Test
    void expiredSessionIsRejected() {
        clock.advance(Duration.ofDays(7));

        assertRejected(OLD_TOKEN);
    }

    @Test
    void deletedMemberIsRejected() {
        ReflectionTestUtils.setField(member, "deletedAt", loginAt);

        assertRejected(OLD_TOKEN);
    }

    @Test
    void losingConcurrentRotationIsRejected() {
        // 같은 토큰으로 들어온 다른 요청이 먼저 교체해서 조건부 UPDATE 가 0건인 경우
        when(authSessionRepository.rotateRefreshToken(eq(SESSION_ID), hashOf(OLD_TOKEN), any(), any()))
                .thenReturn(0);

        assertRejected(OLD_TOKEN);
        verify(jwtTokenProvider, never()).createAccessToken(any(), anyString());
    }

    private byte[] hashOf(String token) {
        byte[] expected = refreshTokenGenerator.hash(token);
        return argThat(actual -> Arrays.equals(actual, expected));
    }

    private void assertRejected(String refreshToken) {
        assertThatThrownBy(() -> authService.refresh(refreshToken))
                .isInstanceOfSatisfying(BusinessException.class, e -> {
                    assertThat(e.getErrorCode()).isEqualTo(ErrorCode.UNAUTHORIZED);
                    assertThat(e.getMessage()).isEqualTo("다시 로그인해 주세요.");
                });
    }
}
