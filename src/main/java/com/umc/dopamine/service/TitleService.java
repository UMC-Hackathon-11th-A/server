package com.umc.dopamine.service;

import com.umc.dopamine.dto.TitleListResponse;
import com.umc.dopamine.dto.TitleListResponse.Item;
import com.umc.dopamine.entity.FeaturedTitle;
import com.umc.dopamine.entity.MemberTitle;
import com.umc.dopamine.entity.Title;
import com.umc.dopamine.repository.FeaturedTitleRepository;
import com.umc.dopamine.repository.MemberTitleRepository;
import com.umc.dopamine.repository.TitleRepository;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 등록된 칭호에 로그인한 회원의 획득 이력과 대표 선택을 연결한다.
 *
 * @author 최준혁
 */
@Service
@RequiredArgsConstructor
public class TitleService {

    private final TitleRepository titleRepository;
    private final MemberTitleRepository memberTitleRepository;
    private final FeaturedTitleRepository featuredTitleRepository;
    private final DemoTitleService demoTitleService;

    @Transactional(readOnly = true)
    public TitleListResponse getTitles(Long memberId) {
        Map<Long, LocalDateTime> earnedAtByTitleId = memberTitleRepository.findAllById_MemberId(memberId).stream()
                .collect(Collectors.toMap(memberTitle -> memberTitle.getId().titleId(), MemberTitle::getEarnedAt));
        Long featuredTitleId = featuredTitleRepository.findById(memberId)
                .map(FeaturedTitle::getTitleId)
                .filter(earnedAtByTitleId::containsKey)
                .orElse(null);

        List<Item> titles = titleRepository.findAllByOrderByIdAsc().stream()
                .map(title -> toItem(title, earnedAtByTitleId.get(title.getId())))
                .toList();
        return new TitleListResponse(featuredTitleId, titles);
    }

    private Item toItem(Title title, LocalDateTime earnedAt) {
        return new Item(title.getId(), title.getName(), demoTitleService.getConditionText(title),
                earnedAt != null, earnedAt);
    }
}
