package com.claimit.repository;

import com.claimit.entity.StatusHistory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface StatusHistoryRepository extends JpaRepository<StatusHistory, Long> {
    List<StatusHistory> findByClaimIdOrderById(Long claimId);

    /** Submission and decision time for every decided claim. */
    @Query("""
            select c.submittedAt, h.changedAt from StatusHistory h, Claim c
            where c.id = h.claimId
              and h.newStatus in (com.insureflow.domain.Enums.ClaimStatus.APPROVED,
                                  com.insureflow.domain.Enums.ClaimStatus.REJECTED)
            """)
    List<Object[]> decisionTimes();
}
