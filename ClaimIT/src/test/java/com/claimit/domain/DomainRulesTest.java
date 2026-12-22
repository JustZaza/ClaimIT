package com.claimit.domain;

import com.claimit.domain.Enums.ClaimStatus;
import com.claimit.domain.Enums.ClaimType;
import com.claimit.domain.Enums.DocumentCategory;
import com.claimit.domain.Enums.PolicyStatus;
import com.claimit.domain.Enums.PolicyType;
import com.claimit.domain.Enums.RiskLevel;
import com.claimit.domain.Enums.Role;
import com.claimit.domain.Enums.RuleOutcome;
import com.claimit.domain.Risk.Assessment;
import com.claimit.domain.Risk.PriorClaim;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DomainRulesTest {
    private static final LocalDate START = LocalDate.of(2026, 1, 1);
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 1);
    private final RiskEngine engine = new RiskEngine(Risk.Settings.defaults());

    private Assessment assess(LocalDate incident, String amount, List<PriorClaim> prior,
                              Set<DocumentCategory> evidence, boolean expected) {
        return engine.assess(new Risk.Facts(1, ClaimType.MOTOR_ACCIDENT, incident, TODAY, new BigDecimal(amount),
                START, new BigDecimal("100000.00"), prior, evidence, expected));
    }

    private static PriorClaim prior(String ref, LocalDate incident, LocalDate submitted) {
        return new PriorClaim(ref, 1, ClaimType.MOTOR_ACCIDENT, incident, submitted);
    }

    private static RuleOutcome outcome(Assessment a, String code) {
        return a.results().stream().filter(r -> r.code().equals(code)).findFirst().orElseThrow().outcome();
    }

    @Test
    void ordinaryClaimScoresZero() {
        var a = assess(LocalDate.of(2026, 6, 1), "5000", List.of(), Set.of(DocumentCategory.PHOTO), true);
        assertEquals(0, a.score());
        assertEquals(RiskLevel.LOW, a.level());
        assertEquals(5, a.results().size());
    }

    @Test
    void bandBoundaries() {
        assertEquals(RiskLevel.LOW, engine.levelFor(24));
        assertEquals(RiskLevel.MEDIUM, engine.levelFor(25));
        assertEquals(RiskLevel.MEDIUM, engine.levelFor(49));
        assertEquals(RiskLevel.HIGH, engine.levelFor(50));
    }

    @Test
    void timingCoversTheFirstThirtyDaysOnly() {
        assertEquals(RuleOutcome.TRIGGERED,
                outcome(assess(START.plusDays(29), "1", List.of(), Set.of(), false), "POLICY_TIMING"));
        assertEquals(RuleOutcome.NOT_TRIGGERED,
                outcome(assess(START.plusDays(30), "1", List.of(), Set.of(), false), "POLICY_TIMING"));
    }

    @Test
    void amountMustBeStrictlyAboveThreshold() {
        var incident = LocalDate.of(2026, 6, 1);
        assertEquals(RuleOutcome.NOT_TRIGGERED,
                outcome(assess(incident, "80000.00", List.of(), Set.of(), false), "HIGH_AMOUNT"));
        assertEquals(RuleOutcome.TRIGGERED,
                outcome(assess(incident, "80000.01", List.of(), Set.of(), false), "HIGH_AMOUNT"));
    }

    @Test
    void duplicatesAreNotAlsoCountedAsFrequency() {
        var incident = LocalDate.of(2026, 6, 10);
        var a = assess(incident, "1", List.of(
                prior("A", incident, TODAY.minusDays(3)),
                prior("B", incident.plusDays(2), TODAY.minusDays(2))), Set.of(), false);
        assertEquals(RuleOutcome.TRIGGERED, outcome(a, "POSSIBLE_DUPLICATE"));
        assertEquals(RuleOutcome.NOT_TRIGGERED, outcome(a, "CLAIM_FREQUENCY"));
        assertEquals(40, a.score());
    }

    @Test
    void frequencyNeedsTwoEarlierClaimsInTheWindow() {
        var one = prior("A", LocalDate.of(2026, 3, 1), TODAY.minusDays(10));
        var two = prior("B", LocalDate.of(2026, 4, 1), TODAY.minusDays(90));
        var old = prior("C", LocalDate.of(2026, 5, 1), TODAY.minusDays(91));
        var incident = LocalDate.of(2026, 8, 1);
        assertEquals(RuleOutcome.TRIGGERED,
                outcome(assess(incident, "1", List.of(one, two), Set.of(), false), "CLAIM_FREQUENCY"));
        assertEquals(RuleOutcome.NOT_TRIGGERED,
                outcome(assess(incident, "1", List.of(one, old), Set.of(), false), "CLAIM_FREQUENCY"));
    }

    @Test
    void missingEvidenceIsSkippedAtSubmissionAndScoredLater() {
        var incident = LocalDate.of(2026, 6, 1);
        assertEquals(RuleOutcome.NOT_EVALUATED,
                outcome(assess(incident, "1", List.of(), Set.of(), false), "MISSING_EVIDENCE"));
        assertEquals(10, assess(incident, "1", List.of(), Set.of(), true).score());
    }

    @Test
    void scoreIsCappedAtOneHundred() {
        var incident = START.plusDays(5);
        var a = assess(incident, "99000", List.of(
                prior("D", incident, TODAY.minusDays(1)),
                prior("A", LocalDate.of(2026, 3, 1), TODAY.minusDays(10)),
                prior("B", LocalDate.of(2026, 4, 1), TODAY.minusDays(20))), Set.of(), true);
        assertEquals(100, a.score());
    }

    @Test
    void workflowRolesAndTransitions() {
        assertTrue(ClaimWorkflow.staffMayMove(Role.OFFICER, ClaimStatus.UNDER_REVIEW, ClaimStatus.APPROVED));
        assertFalse(ClaimWorkflow.staffMayMove(Role.OFFICER, ClaimStatus.ESCALATED, ClaimStatus.APPROVED));
        assertTrue(ClaimWorkflow.staffMayMove(Role.MANAGER, ClaimStatus.ESCALATED, ClaimStatus.APPROVED));
        assertFalse(ClaimWorkflow.staffMayMove(Role.MANAGER, ClaimStatus.SUBMITTED, ClaimStatus.APPROVED));
        assertFalse(ClaimWorkflow.staffMayMove(Role.ADMIN, ClaimStatus.UNDER_REVIEW, ClaimStatus.APPROVED));
        assertFalse(ClaimWorkflow.staffMayMove(Role.CUSTOMER, ClaimStatus.UNDER_REVIEW, ClaimStatus.APPROVED));
        assertTrue(ClaimWorkflow.next(ClaimStatus.CLOSED).isEmpty());
    }

    @Test
    void policyEligibility() {
        var end = LocalDate.of(2026, 12, 31);
        assertTrue(PolicyEligibility.refusalReason(PolicyType.MOTOR, PolicyStatus.ACTIVE, START, end,
                ClaimType.MOTOR_ACCIDENT, START, TODAY).isEmpty());
        assertTrue(PolicyEligibility.refusalReason(PolicyType.MOTOR, PolicyStatus.LAPSED, START, end,
                ClaimType.MOTOR_ACCIDENT, START, TODAY).isPresent());
        assertTrue(PolicyEligibility.refusalReason(PolicyType.HOME, PolicyStatus.ACTIVE, START, end,
                ClaimType.MOTOR_ACCIDENT, START, TODAY).isPresent());
        assertTrue(PolicyEligibility.refusalReason(PolicyType.MOTOR, PolicyStatus.ACTIVE, START, end,
                ClaimType.MOTOR_ACCIDENT, TODAY.plusDays(1), TODAY).isPresent());
        assertTrue(PolicyEligibility.refusalReason(PolicyType.MOTOR, PolicyStatus.ACTIVE, START, end,
                ClaimType.MOTOR_ACCIDENT, START.minusDays(1), TODAY).isPresent());
    }
}
