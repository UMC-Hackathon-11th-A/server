package com.umc.dopamine.global.security;

import com.umc.dopamine.entity.AuthSession;
import com.umc.dopamine.global.exception.BusinessException;
import com.umc.dopamine.global.exception.ErrorCode;
import com.umc.dopamine.repository.AuthSessionRepository;
import java.time.Clock;
import java.time.LocalDateTime;
import org.springframework.stereotype.Component;

/**
 * Authorization 헤더의 액세스 JWT 를 검증하고 현재 로그인 사용자를 돌려준다.
 * 서명·만료뿐 아니라 DB 의 인증 세션 상태까지 확인하므로,
 * 로그아웃한 세션의 토큰은 만료 전(15분 이내)이어도 거부된다.
 */
@Component
public class AccessTokenAuthenticator {

    private static final String BEARER_PREFIX = "Bearer ";

    private final JwtTokenProvider jwtTokenProvider;
    private final AuthSessionRepository authSessionRepository;
    private final Clock clock;

    public AccessTokenAuthenticator(JwtTokenProvider jwtTokenProvider,
                                    AuthSessionRepository authSessionRepository,
                                    Clock clock) {
        this.jwtTokenProvider = jwtTokenProvider;
        this.authSessionRepository = authSessionRepository;
        this.clock = clock;
    }

    // 실패 사유(토큰 없음·위조·만료·세션 폐기 등)는 구분하지 않고 모두 401 UNAUTHORIZED 로 응답한다.
    public AuthMember authenticate(String authorizationHeader) {
        AccessTokenClaims claims = jwtTokenProvider.parseAccessToken(extractToken(authorizationHeader));

        AuthSession session = authSessionRepository.findWithMemberById(claims.sessionId())
                .orElseThrow(AccessTokenAuthenticator::unauthorized);
        LocalDateTime now = LocalDateTime.now(clock);
        if (!session.isActive(now)
                || !session.getMember().getId().equals(claims.memberId())
                || session.getMember().isDeleted()) {
            throw unauthorized();
        }
        return new AuthMember(claims.memberId(), claims.sessionId());
    }

    private String extractToken(String authorizationHeader) {
        if (authorizationHeader == null
                || !authorizationHeader.regionMatches(true, 0, BEARER_PREFIX, 0, BEARER_PREFIX.length())) {
            throw unauthorized();
        }
        String token = authorizationHeader.substring(BEARER_PREFIX.length()).trim();
        if (token.isEmpty()) {
            throw unauthorized();
        }
        return token;
    }

    private static BusinessException unauthorized() {
        return new BusinessException(ErrorCode.UNAUTHORIZED);
    }
}
