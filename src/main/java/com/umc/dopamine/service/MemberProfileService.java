package com.umc.dopamine.service;

import com.umc.dopamine.dto.MemberInfoResponse;
import com.umc.dopamine.entity.Member;
import com.umc.dopamine.global.exception.BusinessException;
import com.umc.dopamine.global.exception.ErrorCode;
import com.umc.dopamine.repository.FeaturedTitleRepository;
import com.umc.dopamine.repository.MemberRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class MemberProfileService {
    private final MemberRepository memberRepository;
    private final FeaturedTitleRepository featuredTitleRepository;

    @Transactional(readOnly = true)
    public MemberInfoResponse getMemberInfo(Long memberId) {
        Member member = memberRepository.findById(memberId).filter(found -> !found.isDeleted())
                .orElseThrow(() -> new BusinessException(ErrorCode.UNAUTHORIZED));
        MemberInfoResponse.FeaturedTitle featured = featuredTitleRepository.findById(memberId)
                .map(value -> value.getEarnedTitle().getTitle())
                .map(title -> new MemberInfoResponse.FeaturedTitle(title.getId(), title.getName()))
                .orElse(null);
        return new MemberInfoResponse(member.getId(), member.getLoginId(), member.getNickname(), featured);
    }

}
