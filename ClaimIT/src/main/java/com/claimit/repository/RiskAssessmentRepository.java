package com.claimit.repository;

import com.claimit.entity.RiskAssessment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface RiskAssessmentRepository extends JpaRepository<RiskAssessment, Long> {
    List<RiskAssessment> findByClaimIdOrderByIdDesc(Long claimId);

    /** Counts each claim once, using its latest assessment. */
    @Query("""
            select a.riskLevel, count(a) from RiskAssessment a
            where a.id in (select max(b.id) from RiskAssessment b group by b.claimId)
            group by a.riskLevel
            """)
    List<Object[]> latestLevelCounts();
}
