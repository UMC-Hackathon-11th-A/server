package com.umc.dopamine.service;

import com.umc.dopamine.dto.FeaturedTitleRequest;
import com.umc.dopamine.dto.FeaturedTitleResponse;
import com.umc.dopamine.entity.FeaturedTitle;
import com.umc.dopamine.entity.MemberTitle;
import com.umc.dopamine.entity.MemberTitleId;
import com.umc.dopamine.entity.Title;
import com.umc.dopamine.global.exception.BusinessException;
import com.umc.dopamine.global.exception.ErrorCode;
import com.umc.dopamine.repository.FeaturedTitleRepository;
import com.umc.dopamine.repository.MemberRepository;
import com.umc.dopamine.repository.MemberTitleRepository;
import com.umc.dopamine.repository.TitleRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class FeaturedTitleService {
    private final MemberRepository memberRepository;
    private final TitleRepository titleRepository;
    private final MemberTitleRepository memberTitleRepository;
    private final FeaturedTitleRepository featuredTitleRepository;

    @Transactional
    public FeaturedTitleResponse selectFeaturedTitle(Long memberId, FeaturedTitleRequest request) {
        memberRepository.findByIdForUpdate(memberId).filter(found -> !found.isDeleted())
                .orElseThrow(() -> new BusinessException(ErrorCode.UNAUTHORIZED));
        if (request == null || request.titleId() == null) {
            throw new BusinessException(ErrorCode.INVALID_INPUT, "titleId를 입력해 주세요.");
        }
        Title title = titleRepository.findById(request.titleId())
                .orElseThrow(() -> new BusinessException(ErrorCode.TITLE_NOT_FOUND));
        MemberTitle earned = memberTitleRepository.findById(new MemberTitleId(memberId, title.getId()))
                .orElseThrow(() -> new BusinessException(ErrorCode.TITLE_NOT_EARNED));
        featuredTitleRepository.findById(memberId).ifPresentOrElse(
                featured -> featured.changeTitle(earned),
                () -> featuredTitleRepository.save(new FeaturedTitle(earned)));
        return new FeaturedTitleResponse(title.getId(), title.getName());
    }
}
