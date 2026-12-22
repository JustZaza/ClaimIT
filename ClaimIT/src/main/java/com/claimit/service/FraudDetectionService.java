package com.claimit.service;

import com.claimit.domain.Enums.ClaimStatus;
import com.claimit.domain.Enums.DocumentCategory;
import com.claimit.domain.Enums.ReviewStatus;
import com.claimit.domain.Risk;
import com.claimit.domain.RiskEngine;
import com.claimit.entity.Claim;
import com.claimit.entity.ClaimDocument;
import com.claimit.entity.RiskAssessment;
import com.claimit.repository.ClaimDocumentRepository;
import com.claimit.repository.ClaimRepository;
import com.claimit.repository.RiskAssessmentRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.stream.Collectors;

/** Loads the facts, runs the rules and stores the result. It never changes the claim itself. */
@Service
public class FraudDetectionService {
    private final RiskEngine engine;
    private final ClaimRepository claims;
    private final ClaimDocumentRepository documents;
    private final RiskAssessmentRepository assessments;
    private final AuditService audit;
    private final Clock clock;

    public FraudDetectionService(RiskEngine engine, ClaimRepository claims, ClaimDocumentRepository documents,
                                 RiskAssessmentRepository assessments, AuditService audit, Clock clock) {
        this.engine = engine;
        this.claims = claims;
        this.documents = documents;
        this.assessments = assessments;
        this.audit = audit;
        this.clock = clock;
    }

    @Transactional
    public RiskAssessment assess(Claim claim, Long actorId) {
        var prior = claims.findEarlier(claim.getCustomer().getId(), claim.getId()).stream()
                .map(c -> new Risk.PriorClaim(c.getClaimReference(), c.getPolicy().getId(), c.getType(),
                        c.getIncidentDate(), localDate(c.getSubmittedAt())))
                .toList();
        var evidence = documents.findByClaimIdOrderById(claim.getId()).stream()
                .filter(d -> d.getReviewStatus() != ReviewStatus.REJECTED)
                .map(ClaimDocument::getCategory)
                .collect(Collectors.<DocumentCategory>toSet());
        var facts = new Risk.Facts(claim.getPolicy().getId(), claim.getType(), claim.getIncidentDate(),
                localDate(claim.getSubmittedAt()), claim.getAmount(), claim.getPolicy().getStartDate(),
                claim.getPolicy().getCoverageLimit(), prior, evidence,
                claim.getStatus() != ClaimStatus.SUBMITTED);
        var saved = assessments.save(new RiskAssessment(claim.getId(), engine.assess(facts), clock.instant()));
        audit.record(actorId, "RISK_ASSESSED", "CLAIM", claim.getId(), saved.getRulesetVersion());
        return saved;
    }

    private LocalDate localDate(Instant instant) {
        return LocalDate.ofInstant(instant, clock.getZone());
    }
}
