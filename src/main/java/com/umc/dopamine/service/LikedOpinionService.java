package com.umc.dopamine.service;

import com.umc.dopamine.dto.LikedOpinionResponse;
import com.umc.dopamine.dto.LikedOpinionResponse.Item;
import com.umc.dopamine.global.exception.BusinessException;
import com.umc.dopamine.global.exception.ErrorCode;
import com.umc.dopamine.repository.LikedOpinionQueryRepository;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 좋아요한 의견 조회와 페이지 범위를 처리한다.
 *
 * @author 최준혁
 */
@Service
@Transactional(readOnly = true)
public class LikedOpinionService {

    private static final int MAX_PAGE_SIZE = 50;

    private final LikedOpinionQueryRepository repository;

    public LikedOpinionService(LikedOpinionQueryRepository repository) {
        this.repository = repository;
    }

    public LikedOpinionResponse getLikedOpinions(long memberId, int page, int size) {
        if (page < 0 || size < 1 || size > MAX_PAGE_SIZE) {
            throw new BusinessException(ErrorCode.INVALID_INPUT, "page는 0 이상, size는 1~50이어야 합니다.");
        }

        long offset = (long) page * size;
        long totalElements = repository.countByMemberId(memberId);
        List<Item> content = offset >= totalElements ? List.of() : repository.findByMemberId(memberId, size, offset);
        return new LikedOpinionResponse(content, page, size, totalElements, offset + size < totalElements);
    }
}
