package com.umc.dopamine.service;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.umc.dopamine.dto.NicknameUpdateRequest;
import com.umc.dopamine.entity.Member;
import com.umc.dopamine.repository.AuthSessionRepository;
import com.umc.dopamine.repository.MemberRepository;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

class MemberNicknameUpdateTest {

    @Test
    void 닉네임_고유_제약이_아닌_무결성_오류는_중복으로_바꾸지_않는다() {
        MemberRepository members = mock(MemberRepository.class);
        MemberValidator validator = mock(MemberValidator.class);
        MemberService service = new MemberService(members, mock(AuthSessionRepository.class), validator, Clock.systemUTC());
        Member member = Member.create("test01", "hash", "기존닉", LocalDateTime.now());
        DataIntegrityViolationException error = new DataIntegrityViolationException("uk_members_login_id");

        when(members.findById(1L)).thenReturn(Optional.of(member));
        when(validator.isValidNickname("새닉네임")).thenReturn(true);
        doThrow(error).when(members).flush();

        assertThatThrownBy(() -> service.updateNickname(1L, new NicknameUpdateRequest("새닉네임")))
                .isSameAs(error);
    }
}
