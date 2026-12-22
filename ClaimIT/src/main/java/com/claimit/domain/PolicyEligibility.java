package com.claimit.domain;

import com.claimit.domain.Enums.ClaimType;
import com.claimit.domain.Enums.PolicyStatus;
import com.claimit.domain.Enums.PolicyType;

import java.time.LocalDate;
import java.util.Optional;

public final class PolicyEligibility {
    private PolicyEligibility() {}

    /** Returns the reason a claim cannot be submitted, or empty if it can. */
    public static Optional<String> refusalReason(PolicyType policyType, PolicyStatus status, LocalDate start,
                                                 LocalDate end, ClaimType claimType, LocalDate incident,
                                                 LocalDate today) {
        if (status != PolicyStatus.ACTIVE) return Optional.of("This policy is not active.");
        if (claimType.policyType() != policyType) return Optional.of("This claim type is not covered by this policy.");
        if (incident.isAfter(today)) return Optional.of("The incident date cannot be in the future.");
        if (incident.isBefore(start) || incident.isAfter(end)) {
            return Optional.of("The incident date is outside the policy's cover period.");
        }
        return Optional.empty();
    }
}
