package com.claimit.domain;

import com.claimit.domain.Enums.ClaimType;
import com.claimit.domain.Enums.DocumentCategory;
import com.claimit.domain.Enums.RiskLevel;
import com.claimit.domain.Enums.RuleOutcome;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;

/** Inputs and outputs of the risk rules. Deliberately free of personal characteristics. */
public final class Risk {
    private Risk() {}

    /** A claim by the same customer that was submitted before the one being assessed. */
    public record PriorClaim(String reference, long policyId, ClaimType type, LocalDate incidentDate,
                             LocalDate submittedOn) {}

    public record Facts(long policyId, ClaimType type, LocalDate incidentDate, LocalDate submittedOn,
                        BigDecimal amount, LocalDate policyStart, BigDecimal coverageLimit,
                        List<PriorClaim> priorClaims, Set<DocumentCategory> evidenceOnFile,
                        boolean evidenceExpected) {}

    /** Demonstration values only. They are not calibrated probabilities or industry standards. */
    public record Settings(String version, int frequencyPoints, int frequencyWindowDays, int frequencyPriorClaims,
                           int timingPoints, int timingDays, int duplicatePoints, int duplicateDayTolerance,
                           int amountPoints, BigDecimal amountShareOfCover, int evidencePoints,
                           int mediumFrom, int highFrom) {
        public static Settings defaults() {
            return new Settings("2026.12-1", 25, 90, 2, 30, 30, 40, 2, 20, new BigDecimal("0.80"), 10, 25, 50);
        }
    }

    public record RuleResult(String code, RuleOutcome outcome, int points, String explanation) {
        static RuleResult triggered(String code, int points, String explanation) {
            return new RuleResult(code, RuleOutcome.TRIGGERED, points, explanation);
        }

        static RuleResult clear(String code, String explanation) {
            return new RuleResult(code, RuleOutcome.NOT_TRIGGERED, 0, explanation);
        }

        static RuleResult skipped(String code, String explanation) {
            return new RuleResult(code, RuleOutcome.NOT_EVALUATED, 0, explanation);
        }
    }

    public record Assessment(int score, RiskLevel level, String rulesetVersion, List<RuleResult> results) {}

    public interface Rule {
        RuleResult evaluate(Facts facts, Settings settings);
    }
}
