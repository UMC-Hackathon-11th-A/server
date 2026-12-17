package com.umc.dopamine.repository;

import static org.assertj.core.api.Assertions.assertThat;

import com.umc.dopamine.entity.Opinion;
import com.umc.dopamine.entity.OpinionLike;
import com.umc.dopamine.entity.OpinionLikeId;
import com.umc.dopamine.entity.Vote;
import com.umc.dopamine.entity.VoteId;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

/** 투표·의견·의견 좋아요 엔티티가 ERD 컬럼대로 저장되고 조회되는지 확인한다. */
@SpringBootTest
@Transactional
class OpinionEntityTest {

    @Autowired
    private VoteRepository voteRepository;

    @Autowired
    private OpinionRepository opinionRepository;

    @Autowired
    private OpinionLikeRepository opinionLikeRepository;

    @Test
    void 투표는_재판과_투표자를_기본키로_저장되고_투표_시각이_채워진다() {
        voteRepository.saveAndFlush(new Vote(1L, 2L, 3L));

        Vote saved = voteRepository.findById(new VoteId(1L, 2L)).orElseThrow();

        assertThat(saved.getOptionId()).isEqualTo(3L);
        assertThat(saved.getVotedAt()).isNotNull();
    }

    @Test
    void 의견은_작성_시각이_채워지고_삭제하면_삭제_시각이_기록된다() {
        Opinion opinion = opinionRepository.saveAndFlush(new Opinion(1L, 2L, "의견 본문"));
        assertThat(opinion.getId()).isNotNull();
        assertThat(opinion.getCreatedAt()).isNotNull();
        assertThat(opinion.getDeletedAt()).isNull();

        LocalDateTime now = LocalDateTime.now();
        opinion.delete(now);
        opinionRepository.flush();

        assertThat(opinionRepository.findById(opinion.getId()).orElseThrow().getDeletedAt()).isEqualTo(now);
    }

    @Test
    void 의견_좋아요는_의견과_좋아요를_누른_회원을_기본키로_저장된다() {
        LocalDateTime likedAt = LocalDateTime.now();
        opinionLikeRepository.saveAndFlush(new OpinionLike(5L, 6L, 1L, 2L, likedAt));

        OpinionLike saved = opinionLikeRepository.findById(new OpinionLikeId(5L, 6L)).orElseThrow();

        assertThat(saved.getTrialId()).isEqualTo(1L);
        assertThat(saved.getAuthorId()).isEqualTo(2L);
        assertThat(saved.getFirstLikedAt()).isEqualTo(likedAt);
        assertThat(saved.getCancelledAt()).isNull();
    }
}
