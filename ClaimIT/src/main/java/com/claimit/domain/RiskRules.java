package com.claimit.domain;

import com.claimit.domain.Risk.Facts;
import com.claimit.domain.Risk.PriorClaim;
import com.claimit.domain.Risk.Rule;
import com.claimit.domain.Risk.RuleResult;
import com.claimit.domain.Risk.Settings;

import java.math.BigDecimal;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.stream.Collectors;

public final class RiskRules {
    private RiskRules() {}

    /** Prior claims that look like the same incident. Shared so that the frequency rule does not count them twice. */
    static List<PriorClaim> possibleDuplicates(Facts f, Settings s) {
        return f.priorClaims().stream()
                .filter(p -> p.policyId() == f.policyId() && p.type() == f.type())
                .filter(p -> Math.abs(ChronoUnit.DAYS.between(p.incidentDate(), f.incidentDate()))
                        <= s.duplicateDayTolerance())
                .toList();
    }

    public static final class ClaimFrequencyRule implements Rule {
        @Override
        public RuleResult evaluate(Facts f, Settings s) {
            var duplicates = possibleDuplicates(f, s);
            var windowStart = f.submittedOn().minusDays(s.frequencyWindowDays());
            long recent = f.priorClaims().stream()
                    .filter(p -> !duplicates.contains(p))
                    .filter(p -> !p.submittedOn().isBefore(windowStart))
                    .count();
            String detail = recent + " other claim(s) by this customer in the previous "
                    + s.frequencyWindowDays() + " days.";
            return recent >= s.frequencyPriorClaims()
                    ? RuleResult.triggered("CLAIM_FREQUENCY", s.frequencyPoints(), detail)
                    : RuleResult.clear("CLAIM_FREQUENCY", detail);
        }
    }

    public static final class PolicyTimingRule implements Rule {
        @Override
        public RuleResult evaluate(Facts f, Settings s) {
            long days = ChronoUnit.DAYS.between(f.policyStart(), f.incidentDate());
            String detail = "Incident happened " + days + " day(s) after the policy started.";
            return days >= 0 && days < s.timingDays()
                    ? RuleResult.triggered("POLICY_TIMING", s.timingPoints(), detail)
                    : RuleResult.clear("POLICY_TIMING", detail);
        }
    }

    public static final class DuplicateClaimRule implements Rule {
        @Override
        public RuleResult evaluate(Facts f, Settings s) {
            var matches = possibleDuplicates(f, s);
            if (matches.isEmpty()) {
                return RuleResult.clear("POSSIBLE_DUPLICATE", "No earlier claim matches this policy, type and date.");
            }
            String refs = matches.stream().map(PriorClaim::reference).sorted().collect(Collectors.joining(", "));
            return RuleResult.triggered("POSSIBLE_DUPLICATE", s.duplicatePoints(),
                    "Same policy and claim type with an incident date within " + s.duplicateDayTolerance()
                            + " days of: " + refs + ". This may be a resubmission or correction.");
        }
    }

    public static final class ClaimAmountRule implements Rule {
        @Override
        public RuleResult evaluate(Facts f, Settings s) {
            if (f.coverageLimit() == null || f.coverageLimit().signum() <= 0) {
                return RuleResult.skipped("HIGH_AMOUNT", "No coverage limit is recorded on the policy.");
            }
            BigDecimal threshold = f.coverageLimit().multiply(s.amountShareOfCover());
            int percent = s.amountShareOfCover().movePointRight(2).intValue();
            boolean above = f.amount().compareTo(threshold) > 0;
            String detail = "Requested amount is " + (above ? "above " : "not above ") + percent
                    + "% of the coverage limit.";
            return above
                    ? RuleResult.triggered("HIGH_AMOUNT", s.amountPoints(), detail)
                    : RuleResult.clear("HIGH_AMOUNT", detail);
        }
    }

    public static final class MissingDocumentRule implements Rule {
        @Override
        public RuleResult evaluate(Facts f, Settings s) {
            var needed = f.type().requiredEvidence();
            if (f.evidenceOnFile().contains(needed)) {
                return RuleResult.clear("MISSING_EVIDENCE", "Required evidence (" + needed + ") is on file.");
            }
            if (!f.evidenceExpected()) {
                return RuleResult.skipped("MISSING_EVIDENCE",
                        "Not checked yet: the claim has only just been submitted.");
            }
            return RuleResult.triggered("MISSING_EVIDENCE", s.evidencePoints(),
                    "Required evidence (" + needed + ") is not on file. Missing evidence is not proof of fraud.");
        }
    }
}
