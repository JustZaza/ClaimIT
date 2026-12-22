package com.claimit.service;

import com.claimit.domain.Enums.ClaimStatus;
import com.claimit.domain.Enums.RiskLevel;
import com.claimit.dto.Dtos.Dashboard;
import com.claimit.repository.ClaimRepository;
import com.claimit.repository.RiskAssessmentRepository;
import com.claimit.repository.StatusHistoryRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.EnumMap;
import java.util.Map;
import java.util.OptionalDouble;

@Service
@Transactional(readOnly = true)
public class ReportingService {
    private final ClaimRepository claims;
    private final RiskAssessmentRepository assessments;
    private final StatusHistoryRepository history;

    public ReportingService(ClaimRepository claims, RiskAssessmentRepository assessments,
                            StatusHistoryRepository history) {
        this.claims = claims;
        this.assessments = assessments;
        this.history = history;
    }

    public Dashboard dashboard() {
        Map<ClaimStatus, Long> byStatus = new EnumMap<>(ClaimStatus.class);
        long total = 0;
        BigDecimal requested = BigDecimal.ZERO;
        for (Object[] row : claims.totalsByStatus()) {
            byStatus.put((ClaimStatus) row[0], (Long) row[1]);
            total += (Long) row[1];
            requested = requested.add((BigDecimal) row[2]);
        }
        Map<RiskLevel, Long> byLevel = new EnumMap<>(RiskLevel.class);
        for (Object[] row : assessments.latestLevelCounts()) {
            byLevel.put((RiskLevel) row[0], (Long) row[1]);
        }
        OptionalDouble days = history.decisionTimes().stream()
                .mapToDouble(row -> Duration.between((Instant) row[0], (Instant) row[1]).toMinutes() / 1440.0)
                .average();
        return new Dashboard(byStatus, byLevel, total, requested, days.isPresent() ? days.getAsDouble() : null);
    }
}
