package com.umc.dopamine.repository;

import com.umc.dopamine.entity.MemberTitle;
import com.umc.dopamine.entity.MemberTitleId;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MemberTitleRepository extends JpaRepository<MemberTitle, MemberTitleId> {

    List<MemberTitle> findAllById_MemberId(Long memberId);
}
