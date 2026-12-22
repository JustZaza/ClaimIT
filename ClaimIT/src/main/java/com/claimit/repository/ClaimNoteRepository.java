package com.claimit.repository;

import com.claimit.entity.ClaimNote;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ClaimNoteRepository extends JpaRepository<ClaimNote, Long> {
    List<ClaimNote> findByClaimIdOrderById(Long claimId);
}
