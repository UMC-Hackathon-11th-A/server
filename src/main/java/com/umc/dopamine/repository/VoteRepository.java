package com.umc.dopamine.repository;

import com.umc.dopamine.entity.Vote;
import com.umc.dopamine.entity.VoteId;
import org.springframework.data.jpa.repository.JpaRepository;

public interface VoteRepository extends JpaRepository<Vote, VoteId> {
}
