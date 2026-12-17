package com.umc.dopamine.repository;

import com.umc.dopamine.entity.OpinionLike;
import com.umc.dopamine.entity.OpinionLikeId;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OpinionLikeRepository extends JpaRepository<OpinionLike, OpinionLikeId> {
}
