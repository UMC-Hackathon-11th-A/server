package com.umc.dopamine.global.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.umc.dopamine.entity.AuthSession;
import com.umc.dopamine.entity.Member;
import com.umc.dopamine.global.config.AuthProperties;
import com.umc.dopamine.global.config.JwtProperties;
import com.umc.dopamine.global.exception.BusinessException;
import com.umc.dopamine.global.exception.ErrorCode;
import com.umc.dopamine.repository.AuthSessionRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

/**
 * 액세스 토큰 검증: 서명·만료가 맞아도 DB 세션 상태가 나쁘면 401 인지 확인한다.
 */
class AccessTokenAuthenticatorTest {

    private static final String SECRET = "test-secret-key-for-unit-tests-only-32bytes!";
    private static final String SESSION_ID = "11111111-2222-3333-4444-555555555555";
    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");

    private final Clock clock = Clock.fixed(Instant.now(), SEOUL);
    private final LocalDateTime now = LocalDateTime.now(clock);
    private final JwtTokenProvider jwtTokenProvider = new JwtTokenProvider(
            new JwtProperties(SECRET), new AuthProperties(null, null, 0, null, null), clock);
    private final AuthSessionRepository authSessionRepository = mock(AuthSessionRepository.class);
    private final AccessTokenAuthenticator authenticator =
            new AccessTokenAuthenticator(jwtTokenProvider, authSessionRepository, clock);

    private Member member;
    private AuthSession session;

    @BeforeEach
    void setUp() {
        member = Member.create("dopa01", "hash", "도파민러", now);
        ReflectionTestUtils.setField(member, "id", 7L);
        session = AuthSession.create(SESSION_ID, member, new byte[32], now, now.plusDays(7));
        when(authSessionRepository.findWithMemberById(SESSION_ID)).thenReturn(Optional.of(session));
    }

    @Test
    void validTokenAndActiveSessionReturnLoginMember() {
        AuthMember authMember = authenticator.authenticate(bearer(7L));

        assertThat(authMember).isEqualTo(new AuthMember(7L, SESSION_ID));
    }

    @Test
    void schemeIsCaseInsensitive() {
        String header = "bearer " + jwtTokenProvider.createAccessToken(7L, SESSION_ID);

        assertThat(authenticator.authenticate(header).memberId()).isEqualTo(7L);
    }

    @Test
    void missingOrMalformedHeaderIsUnauthorized() {
        String token = jwtTokenProvider.createAccessToken(7L, SESSION_ID);

        assertUnauthorized(null);
        assertUnauthorized("");
        assertUnauthorized(token);              // Bearer 접두어 없음
        assertUnauthorized("Basic " + token);
        assertUnauthorized("Bearer ");
    }

    @Test
    void unknownSessionIsUnauthorized() {
        when(authSessionRepository.findWithMemberById(SESSION_ID)).thenReturn(Optional.empty());

        assertUnauthorized(bearer(7L));
    }

    @Test
    void revokedSessionIsUnauthorizedEvenIfTokenNotExpired() {
        session.revoke(now);

        assertUnauthorized(bearer(7L));
    }

    @Test
    void expiredSessionIsUnauthorized() {
        ReflectionTestUtils.setField(session, "expiresAt", now);

        assertUnauthorized(bearer(7L));
    }

    @Test
    void sessionOfAnotherMemberIsUnauthorized() {
        assertUnauthorized(bearer(8L));
    }

    @Test
    void deletedMemberIsUnauthorized() {
        ReflectionTestUtils.setField(member, "deletedAt", now);

        assertUnauthorized(bearer(7L));
    }

    private String bearer(Long memberId) {
        return "Bearer " + jwtTokenProvider.createAccessToken(memberId, SESSION_ID);
    }

    private void assertUnauthorized(String header) {
        assertThatThrownBy(() -> authenticator.authenticate(header))
                .isInstanceOfSatisfying(BusinessException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.UNAUTHORIZED));
    }
}
