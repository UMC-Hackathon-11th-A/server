package com.umc.dopamine.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.umc.dopamine.dto.LoginRequest;
import com.umc.dopamine.dto.LoginResult;
import com.umc.dopamine.dto.SignupRequest;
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
import java.sql.SQLException;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * AuthService 단위 테스트: 가입 검증 순서, 비밀번호 해시, 중복 경합 변환, 로그인 잠금.
 */
class AuthServiceTest {

    private static final String PASSWORD = "dopa1234!";

    private MemberRepository memberRepository;
    private AuthSessionRepository authSessionRepository;
    private JwtTokenProvider jwtTokenProvider;
    private final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder();
    private final MutableClock clock = new MutableClock(Instant.parse("2026-12-17T01:00:00Z"), ZoneId.of("Asia/Seoul"));
    private AuthService authService;

    @BeforeEach
    void setUp() {
        memberRepository = mock(MemberRepository.class);
        authSessionRepository = mock(AuthSessionRepository.class);
        jwtTokenProvider = mock(JwtTokenProvider.class);
        when(jwtTokenProvider.createAccessToken(any(), anyString())).thenReturn("access-token");
        authService = new AuthService(
                memberRepository,
                authSessionRepository,
                new MemberValidator(new NicknamePolicyProperties(List.of("관리자"))),
                passwordEncoder,
                jwtTokenProvider,
                new RefreshTokenGenerator(),
                new AuthProperties(null, null, 0, null, null),
                clock
        );
    }

    @Test
    void signupStoresHashedPassword() {
        when(memberRepository.saveAndFlush(any(Member.class))).thenAnswer(invocation -> invocation.getArgument(0));

        authService.signup(new SignupRequest("dopa01", PASSWORD, PASSWORD, "도파민러"));

        ArgumentCaptor<Member> captor = ArgumentCaptor.forClass(Member.class);
        verify(memberRepository).saveAndFlush(captor.capture());
        Member saved = captor.getValue();
        assertThat(saved.getPasswordHash()).isNotEqualTo(PASSWORD);
        assertThat(passwordEncoder.matches(PASSWORD, saved.getPasswordHash())).isTrue();
        assertThat(saved.getFailedLoginCount()).isZero();
    }

    @Test
    void signupRejectsInvalidFormatBeforeOtherRules() {
        // 형식 위반(비밀번호에 숫자 없음)이 확인 불일치보다 먼저 걸린다.
        assertErrorCode(() -> authService.signup(new SignupRequest("dopa01", "abcdefgh", "different", "도파민러")),
                ErrorCode.INVALID_INPUT);
        assertErrorCode(() -> authService.signup(new SignupRequest(null, PASSWORD, PASSWORD, "도파민러")),
                ErrorCode.INVALID_INPUT);
        assertErrorCode(() -> authService.signup(new SignupRequest("dopa01", PASSWORD, null, "도파민러")),
                ErrorCode.INVALID_INPUT);
    }

    @Test
    void signupRejectsPasswordRules() {
        assertErrorCode(() -> authService.signup(new SignupRequest("dopa0123", "dopa0123", "dopa0123", "도파민러")),
                ErrorCode.PASSWORD_SAME_AS_LOGIN_ID);
        assertErrorCode(() -> authService.signup(new SignupRequest("dopa01", PASSWORD, "dopa1234?", "도파민러")),
                ErrorCode.PASSWORD_MISMATCH);
        assertErrorCode(() -> authService.signup(new SignupRequest("dopa01", PASSWORD, PASSWORD, "나는관리자")),
                ErrorCode.NICKNAME_FORBIDDEN_WORD);
    }

    @Test
    void signupRejectsDuplicates() {
        when(memberRepository.existsByLoginId("dopa01")).thenReturn(true);
        assertErrorCode(() -> authService.signup(new SignupRequest("dopa01", PASSWORD, PASSWORD, "도파민러")),
                ErrorCode.LOGIN_ID_DUPLICATED);

        when(memberRepository.existsByNickname("도파민러")).thenReturn(true);
        assertErrorCode(() -> authService.signup(new SignupRequest("dopa02", PASSWORD, PASSWORD, "도파민러")),
                ErrorCode.NICKNAME_DUPLICATED);
        verify(memberRepository, never()).saveAndFlush(any());
    }

    @Test
    void signupConvertsUniqueViolationRaceTo409() {
        when(memberRepository.saveAndFlush(any(Member.class))).thenThrow(new DataIntegrityViolationException(
                "duplicate", new SQLException("Duplicate entry 'dopa01' for key 'members.uk_members_login_id'")));
        assertErrorCode(() -> authService.signup(new SignupRequest("dopa01", PASSWORD, PASSWORD, "도파민러")),
                ErrorCode.LOGIN_ID_DUPLICATED);

        when(memberRepository.saveAndFlush(any(Member.class))).thenThrow(new DataIntegrityViolationException(
                "duplicate", new SQLException("Duplicate entry for key 'members.UK_MEMBERS_NICKNAME'")));
        assertErrorCode(() -> authService.signup(new SignupRequest("dopa01", PASSWORD, PASSWORD, "도파민러")),
                ErrorCode.NICKNAME_DUPLICATED);
    }

    @Test
    void loginRequiresBothFields() {
        assertThatThrownBy(() -> authService.login(new LoginRequest("dopa01", " ")))
                .isInstanceOf(BusinessException.class)
                .hasMessage("아이디와 비밀번호를 입력해 주세요.");
    }

    @Test
    void loginFailsWithSameErrorForUnknownAndWrongPassword() {
        when(memberRepository.findByLoginId("nobody")).thenReturn(Optional.empty());
        assertErrorCode(() -> authService.login(new LoginRequest("nobody", PASSWORD)), ErrorCode.LOGIN_FAILED);

        Member member = savedMember();
        assertErrorCode(() -> authService.login(new LoginRequest("dopa01", "wrong1234")), ErrorCode.LOGIN_FAILED);
        assertThat(member.getFailedLoginCount()).isEqualTo(1);
    }

    @Test
    void fiveFailuresLockForOneMinuteThenUnlock() {
        Member member = savedMember();
        for (int i = 0; i < 5; i++) {
            assertErrorCode(() -> authService.login(new LoginRequest("dopa01", "wrong1234")), ErrorCode.LOGIN_FAILED);
        }
        assertThat(member.getFailedLoginCount()).isEqualTo(5);
        assertThat(member.getLockedUntil()).isEqualTo(LocalDateTime.now(clock).plusMinutes(1));

        // 잠금 중에는 비밀번호가 맞아도 429
        assertErrorCode(() -> authService.login(new LoginRequest("dopa01", PASSWORD)), ErrorCode.LOGIN_LOCKED);

        clock.advance(Duration.ofSeconds(59));
        assertErrorCode(() -> authService.login(new LoginRequest("dopa01", PASSWORD)), ErrorCode.LOGIN_LOCKED);

        clock.advance(Duration.ofSeconds(1));
        LoginResult result = authService.login(new LoginRequest("dopa01", PASSWORD));
        assertThat(result.response().accessToken()).isEqualTo("access-token");
        assertThat(member.getFailedLoginCount()).isZero();
        assertThat(member.getLockedUntil()).isNull();
    }

    @Test
    void loginSuccessResetsFailuresAndCreatesSevenDaySession() {
        Member member = savedMember();
        assertErrorCode(() -> authService.login(new LoginRequest("dopa01", "wrong1234")), ErrorCode.LOGIN_FAILED);

        LoginResult result = authService.login(new LoginRequest("dopa01", PASSWORD));

        assertThat(member.getFailedLoginCount()).isZero();
        assertThat(result.response().tokenType()).isEqualTo("Bearer");
        assertThat(result.response().nickname()).isEqualTo("도파민러");
        assertThat(result.refreshToken()).isNotBlank();

        ArgumentCaptor<AuthSession> captor = ArgumentCaptor.forClass(AuthSession.class);
        verify(authSessionRepository).save(captor.capture());
        AuthSession session = captor.getValue();
        LocalDateTime now = LocalDateTime.now(clock);
        assertThat(session.getId()).hasSize(36);
        assertThat(session.getRefreshTokenHash())
                .hasSize(32)
                .isEqualTo(new RefreshTokenGenerator().hash(result.refreshToken()));
        assertThat(session.getExpiresAt()).isEqualTo(now.plusDays(7));
        verify(jwtTokenProvider).createAccessToken(member.getId(), session.getId());
    }

    private Member savedMember() {
        Member member = Member.create("dopa01", passwordEncoder.encode(PASSWORD), "도파민러", LocalDateTime.now(clock));
        when(memberRepository.findByLoginId("dopa01")).thenReturn(Optional.of(member));
        return member;
    }

    private void assertErrorCode(Runnable action, ErrorCode expected) {
        assertThatThrownBy(action::run)
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(expected);
    }
}
