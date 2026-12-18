package com.umc.dopamine.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import com.umc.dopamine.entity.Member;
import com.umc.dopamine.global.exception.BusinessException;
import com.umc.dopamine.global.exception.ErrorCode;
import com.umc.dopamine.global.security.AuthMember;
import com.umc.dopamine.repository.AuthSessionRepository;
import com.umc.dopamine.repository.MemberRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

/**
 * MemberService.withdraw 단위 테스트.
 */
class MemberServiceWithdrawTest {

    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-18T03:00:00Z"), SEOUL);
    private static final LocalDateTime NOW = LocalDateTime.now(CLOCK);

    private MemberRepository memberRepository;
    private AuthSessionRepository authSessionRepository;
    private MemberService memberService;

    @BeforeEach
    void setUp() {
        memberRepository = mock(MemberRepository.class);
        authSessionRepository = mock(AuthSessionRepository.class);
        memberService = new MemberService(memberRepository, authSessionRepository, mock(MemberValidator.class), CLOCK);
    }

    @Test
    void withdrawRecordsDeletedAtAndRevokesAllSessions() {
        Member member = member(1L);
        given(memberRepository.findById(1L)).willReturn(Optional.of(member));

        memberService.withdraw(new AuthMember(1L, "session-1"));

        assertThat(member.isDeleted()).isTrue();
        assertThat(ReflectionTestUtils.getField(member, "deletedAt")).isEqualTo(NOW);
        verify(authSessionRepository).revokeAllActiveByMemberId(1L, NOW);
    }

    @Test
    void missingMemberIsUnauthorized() {
        given(memberRepository.findById(1L)).willReturn(Optional.empty());

        assertUnauthorized(new AuthMember(1L, "session-1"));
    }

    @Test
    void alreadyWithdrawnMemberIsUnauthorized() {
        Member member = member(1L);
        member.withdraw(NOW.minusDays(1));
        given(memberRepository.findById(1L)).willReturn(Optional.of(member));

        assertUnauthorized(new AuthMember(1L, "session-1"));
        assertThat(ReflectionTestUtils.getField(member, "deletedAt")).isEqualTo(NOW.minusDays(1));
    }

    private void assertUnauthorized(AuthMember authMember) {
        assertThatThrownBy(() -> memberService.withdraw(authMember))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.UNAUTHORIZED);
        verify(authSessionRepository, never()).revokeAllActiveByMemberId(anyLong(), any());
    }

    private Member member(Long id) {
        Member member = Member.create("dopa01", "hash", "도파민러", NOW.minusDays(7));
        ReflectionTestUtils.setField(member, "id", id);
        return member;
    }
}
