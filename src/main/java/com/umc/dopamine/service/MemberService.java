package com.umc.dopamine.service;

import com.umc.dopamine.dto.AvailabilityResponse;
import com.umc.dopamine.entity.Member;
import com.umc.dopamine.global.exception.BusinessException;
import com.umc.dopamine.global.exception.ErrorCode;
import com.umc.dopamine.global.security.AuthMember;
import com.umc.dopamine.repository.AuthSessionRepository;
import com.umc.dopamine.repository.MemberRepository;
import java.time.Clock;
import java.time.LocalDateTime;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 회원 관련 비즈니스 로직. 아이디·닉네임 사용 가능 여부 확인과 회원 탈퇴를 담당한다.
 */
@Service
@Transactional(readOnly = true)
public class MemberService {

    static final String INVALID_LOGIN_ID_MESSAGE = "아이디는 영문 소문자와 숫자 4~8자여야 합니다.";
    static final String INVALID_NICKNAME_MESSAGE = "닉네임은 한글·영문·숫자 2~10자여야 합니다.";

    private final MemberRepository memberRepository;
    private final AuthSessionRepository authSessionRepository;
    private final MemberValidator memberValidator;
    private final Clock clock;

    public MemberService(MemberRepository memberRepository, AuthSessionRepository authSessionRepository,
                         MemberValidator memberValidator, Clock clock) {
        this.memberRepository = memberRepository;
        this.authSessionRepository = authSessionRepository;
        this.memberValidator = memberValidator;
        this.clock = clock;
    }

    /**
     * 같은 경로에서 쿼리 파라미터로 아이디/닉네임 확인을 나눈다.
     * 둘 다 없거나 둘 다 있으면 어느 쪽을 확인할지 알 수 없으므로 입력 오류로 본다.
     */
    public AvailabilityResponse checkAvailability(String loginId, String nickname) {
        if ((loginId == null) == (nickname == null)) {
            throw new BusinessException(ErrorCode.INVALID_INPUT);
        }
        if (loginId != null) {
            return checkLoginIdAvailability(loginId);
        }
        return checkNicknameAvailability(nickname);
    }

    public AvailabilityResponse checkLoginIdAvailability(String loginId) {
        if (!memberValidator.isValidLoginId(loginId)) {
            throw new BusinessException(ErrorCode.INVALID_INPUT, INVALID_LOGIN_ID_MESSAGE);
        }
        return new AvailabilityResponse(!memberRepository.existsByLoginId(loginId));
    }

    public AvailabilityResponse checkNicknameAvailability(String nickname) {
        if (!memberValidator.isValidNickname(nickname)) {
            throw new BusinessException(ErrorCode.INVALID_INPUT, INVALID_NICKNAME_MESSAGE);
        }
        if (memberValidator.containsForbiddenWord(nickname)) {
            throw new BusinessException(ErrorCode.NICKNAME_FORBIDDEN_WORD);
        }
        return new AvailabilityResponse(!memberRepository.existsByNickname(nickname));
    }

    // 회원 탈퇴: 탈퇴 시각을 기록하고 이 회원의 모든 활성 세션을 폐기한다.
    // 아이디·닉네임은 고유 제약이 그대로라 탈퇴 후에도 다시 쓸 수 없다.
    @Transactional
    public void withdraw(AuthMember authMember) {
        Member member = memberRepository.findById(authMember.memberId())
                .filter(found -> !found.isDeleted())
                .orElseThrow(() -> new BusinessException(ErrorCode.UNAUTHORIZED));
        LocalDateTime now = LocalDateTime.now(clock);
        member.withdraw(now);
        authSessionRepository.revokeAllActiveByMemberId(member.getId(), now);
    }
}
