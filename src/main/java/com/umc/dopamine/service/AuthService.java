package com.umc.dopamine.service;

import com.umc.dopamine.dto.LoginRequest;
import com.umc.dopamine.dto.LoginResponse;
import com.umc.dopamine.dto.LoginResult;
import com.umc.dopamine.dto.RefreshResponse;
import com.umc.dopamine.dto.RefreshResult;
import com.umc.dopamine.dto.SignupRequest;
import com.umc.dopamine.dto.SignupResponse;
import com.umc.dopamine.entity.AuthSession;
import com.umc.dopamine.entity.Member;
import com.umc.dopamine.global.config.AuthProperties;
import com.umc.dopamine.global.exception.BusinessException;
import com.umc.dopamine.global.exception.ErrorCode;
import com.umc.dopamine.global.security.AuthMember;
import com.umc.dopamine.global.security.JwtTokenProvider;
import com.umc.dopamine.global.security.RefreshTokenGenerator;
import com.umc.dopamine.repository.AuthSessionRepository;
import com.umc.dopamine.repository.MemberRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Locale;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 회원가입·로그인·로그아웃·토큰 재발급 비즈니스 로직.
 * 형식·중복 검증, 비밀번호 해시, 로그인 실패 잠금, 토큰·인증 세션 발급을 담당한다.
 */
@Service
public class AuthService {

    static final String LOGIN_INPUT_REQUIRED_MESSAGE = "아이디와 비밀번호를 입력해 주세요.";
    // 재발급 실패는 코드는 UNAUTHORIZED 그대로, 메시지만 재로그인 안내로 바꾼다.
    static final String REFRESH_REJECTED_MESSAGE = "다시 로그인해 주세요.";

    private final MemberRepository memberRepository;
    private final AuthSessionRepository authSessionRepository;
    private final MemberValidator memberValidator;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider jwtTokenProvider;
    private final RefreshTokenGenerator refreshTokenGenerator;
    private final AuthProperties authProperties;
    private final Clock clock;

    public AuthService(MemberRepository memberRepository,
                       AuthSessionRepository authSessionRepository,
                       MemberValidator memberValidator,
                       PasswordEncoder passwordEncoder,
                       JwtTokenProvider jwtTokenProvider,
                       RefreshTokenGenerator refreshTokenGenerator,
                       AuthProperties authProperties,
                       Clock clock) {
        this.memberRepository = memberRepository;
        this.authSessionRepository = authSessionRepository;
        this.memberValidator = memberValidator;
        this.passwordEncoder = passwordEncoder;
        this.jwtTokenProvider = jwtTokenProvider;
        this.refreshTokenGenerator = refreshTokenGenerator;
        this.authProperties = authProperties;
        this.clock = clock;
    }

    /**
     * 회원가입. 검증 순서: 형식 → 비밀번호 규칙 → 금칙어 → 중복.
     * 트랜잭션을 걸지 않고 saveAndFlush 로 바로 저장해, 동시 가입으로 UNIQUE 제약이 깨지면 409 로 바꾼다.
     */
    public SignupResponse signup(SignupRequest request) {
        validateSignupRequest(request);

        if (memberRepository.existsByLoginId(request.loginId())) {
            throw new BusinessException(ErrorCode.LOGIN_ID_DUPLICATED);
        }
        if (memberRepository.existsByNickname(request.nickname())) {
            throw new BusinessException(ErrorCode.NICKNAME_DUPLICATED);
        }

        Member member = Member.create(
                request.loginId(),
                passwordEncoder.encode(request.password()),
                request.nickname(),
                LocalDateTime.now(clock)
        );
        try {
            return new SignupResponse(memberRepository.saveAndFlush(member).getId());
        } catch (DataIntegrityViolationException e) {
            throw toDuplicateException(e);
        }
    }

    /**
     * 로그인. 어느 값이 틀렸는지는 알려 주지 않고, 연속 실패 시 잠근다.
     * 실패 횟수 증가는 예외를 던져도 저장되어야 하므로 BusinessException 에서는 롤백하지 않는다.
     */
    @Transactional(noRollbackFor = BusinessException.class)
    public LoginResult login(LoginRequest request) {
        if (isBlank(request.loginId()) || isBlank(request.password())) {
            throw new BusinessException(ErrorCode.INVALID_INPUT, LOGIN_INPUT_REQUIRED_MESSAGE);
        }

        // 없는 아이디는 실패 횟수를 셀 대상이 없으므로 LOGIN_FAILED 만 응답한다.
        Member member = memberRepository.findByLoginId(request.loginId())
                .filter(found -> !found.isDeleted())
                .orElseThrow(() -> new BusinessException(ErrorCode.LOGIN_FAILED));

        LocalDateTime now = LocalDateTime.now(clock);
        member.releaseExpiredLock(now);
        if (member.isLocked(now)) {
            throw new BusinessException(ErrorCode.LOGIN_LOCKED);
        }

        if (!passwordEncoder.matches(request.password(), member.getPasswordHash())) {
            member.recordLoginFailure(now, authProperties.maxLoginFailures(), authProperties.loginLockDuration());
            throw new BusinessException(ErrorCode.LOGIN_FAILED);
        }

        member.recordLoginSuccess();
        return issueTokens(member, now);
    }

    // 로그아웃: 현재 요청의 인증 세션만 폐기한다. 같은 계정의 다른 기기 세션은 그대로 둔다.
    @Transactional
    public void logout(AuthMember authMember) {
        AuthSession session = authSessionRepository.findById(authMember.sessionId())
                .orElseThrow(() -> new BusinessException(ErrorCode.UNAUTHORIZED));
        LocalDateTime now = LocalDateTime.now(clock);
        // 인터셉터 검증 직후 다른 요청이 먼저 로그아웃한 경우도 이미 폐기된 세션으로 본다.
        if (!session.isActive(now)) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED);
        }
        session.revoke(now);
    }

    // 토큰 재발급: 리프레시 토큰을 새 값으로 교체하고(옛 토큰은 즉시 무효) 같은 세션으로 액세스 JWT 를 새로 발급한다.
    // 세션 만료 시각은 로그인 + 7일로 고정이며 재발급해도 늘리지 않는다.
    @Transactional
    public RefreshResult refresh(String refreshToken) {
        if (isBlank(refreshToken)) {
            throw refreshRejected();
        }
        byte[] oldHash = refreshTokenGenerator.hash(refreshToken);
        AuthSession session = authSessionRepository.findWithMemberByRefreshTokenHash(oldHash)
                .orElseThrow(AuthService::refreshRejected);
        LocalDateTime now = LocalDateTime.now(clock);
        if (!session.isActive(now) || session.getMember().isDeleted()) {
            throw refreshRejected();
        }

        String newRefreshToken = refreshTokenGenerator.generate();
        // 조건부 UPDATE 로 교체한다. 같은 토큰으로 동시에 들어온 다른 요청이 먼저 바꿨다면 0건이라 실패한다.
        int rotated = authSessionRepository.rotateRefreshToken(
                session.getId(), oldHash, refreshTokenGenerator.hash(newRefreshToken), now);
        if (rotated != 1) {
            throw refreshRejected();
        }

        String accessToken = jwtTokenProvider.createAccessToken(session.getMember().getId(), session.getId());
        return new RefreshResult(
                RefreshResponse.bearer(accessToken),
                newRefreshToken,
                Duration.between(now, session.getExpiresAt())
        );
    }

    private static BusinessException refreshRejected() {
        return new BusinessException(ErrorCode.UNAUTHORIZED, REFRESH_REJECTED_MESSAGE);
    }

    // 로그인 1회마다 인증 세션을 새로 만들고, 세션 식별자를 액세스 JWT 에 담는다.
    private LoginResult issueTokens(Member member, LocalDateTime now) {
        String sessionId = UUID.randomUUID().toString();
        String refreshToken = refreshTokenGenerator.generate();
        authSessionRepository.save(AuthSession.create(
                sessionId,
                member,
                refreshTokenGenerator.hash(refreshToken),
                now,
                now.plus(authProperties.refreshSessionValidity())
        ));

        String accessToken = jwtTokenProvider.createAccessToken(member.getId(), sessionId);
        return new LoginResult(
                LoginResponse.bearer(accessToken, member.getId(), member.getNickname()),
                refreshToken
        );
    }

    private void validateSignupRequest(SignupRequest request) {
        if (!memberValidator.isValidLoginId(request.loginId())
                || !memberValidator.isValidPassword(request.password())
                || request.passwordConfirm() == null
                || !memberValidator.isValidNickname(request.nickname())) {
            throw new BusinessException(ErrorCode.INVALID_INPUT);
        }
        if (request.password().equals(request.loginId())) {
            throw new BusinessException(ErrorCode.PASSWORD_SAME_AS_LOGIN_ID);
        }
        if (!request.password().equals(request.passwordConfirm())) {
            throw new BusinessException(ErrorCode.PASSWORD_MISMATCH);
        }
        if (memberValidator.containsForbiddenWord(request.nickname())) {
            throw new BusinessException(ErrorCode.NICKNAME_FORBIDDEN_WORD);
        }
    }

    // DB 오류 메시지에 들어 있는 UNIQUE 제약 이름으로 어느 값이 중복인지 판단한다.
    private RuntimeException toDuplicateException(DataIntegrityViolationException e) {
        String message = String.valueOf(e.getMostSpecificCause().getMessage()).toLowerCase(Locale.ROOT);
        if (message.contains(Member.UK_LOGIN_ID)) {
            return new BusinessException(ErrorCode.LOGIN_ID_DUPLICATED);
        }
        if (message.contains(Member.UK_NICKNAME)) {
            return new BusinessException(ErrorCode.NICKNAME_DUPLICATED);
        }
        return e;
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
