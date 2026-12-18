package com.umc.dopamine.service;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.umc.dopamine.dto.VoteRequest;
import com.umc.dopamine.entity.VoteId;
import com.umc.dopamine.repository.TrialOptionRepository;
import com.umc.dopamine.repository.TrialRepository;
import com.umc.dopamine.repository.VoteRepository;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

class VoteServiceTest {

    @Test
    void 다른_무결성_오류는_중복_투표로_바꾸지_않는다() {
        TrialRepository trials = mock(TrialRepository.class);
        TrialOptionRepository options = mock(TrialOptionRepository.class);
        VoteRepository votes = mock(VoteRepository.class);
        VoteTransactionService transaction = mock(VoteTransactionService.class);
        VoteService service = new VoteService(trials, options, votes, transaction);
        DataIntegrityViolationException error = new DataIntegrityViolationException("other constraint failed");

        when(trials.existsById(1L)).thenReturn(true);
        when(options.existsByIdAndTrial_Id(2L, 1L)).thenReturn(true);
        when(votes.existsById(any(VoteId.class))).thenReturn(false);
        doThrow(error).when(transaction).createVote(1L, 3L, 2L);

        assertThatThrownBy(() -> service.createVote(1L, 3L, new VoteRequest(2L)))
                .isSameAs(error);
    }
}
