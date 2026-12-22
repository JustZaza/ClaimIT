package com.claimit.domain;

import com.claimit.domain.Enums.ClaimStatus;
import com.claimit.domain.Enums.Role;

import java.util.EnumSet;
import java.util.Set;

/** The claim lifecycle: which status changes exist and who may make them. */
public final class ClaimWorkflow {
    private ClaimWorkflow() {}

    public static Set<ClaimStatus> next(ClaimStatus from) {
        return switch (from) {
            case SUBMITTED -> EnumSet.of(ClaimStatus.UNDER_REVIEW);
            case UNDER_REVIEW -> EnumSet.of(ClaimStatus.MORE_INFO_REQUIRED, ClaimStatus.APPROVED,
                    ClaimStatus.REJECTED, ClaimStatus.ESCALATED);
            case MORE_INFO_REQUIRED -> EnumSet.of(ClaimStatus.UNDER_REVIEW);
            case ESCALATED -> EnumSet.of(ClaimStatus.UNDER_REVIEW, ClaimStatus.APPROVED, ClaimStatus.REJECTED);
            case APPROVED, REJECTED -> EnumSet.of(ClaimStatus.CLOSED);
            case CLOSED -> EnumSet.noneOf(ClaimStatus.class);
        };
    }

    /**
     * Whether a staff member with this role may move a claim. Whether an officer is actually
     * assigned to the claim is checked separately. Only a manager can act on an escalated claim.
     */
    public static boolean staffMayMove(Role role, ClaimStatus from, ClaimStatus to) {
        if (!next(from).contains(to)) return false;
        return switch (role) {
            case MANAGER -> true;
            case OFFICER -> from != ClaimStatus.ESCALATED;
            case CUSTOMER, ADMIN -> false;
        };
    }

    /** A decision has been made (or the claim is closed), so evidence and assignment are frozen. */
    public static boolean isDecided(ClaimStatus status) {
        return status == ClaimStatus.APPROVED || status == ClaimStatus.REJECTED || status == ClaimStatus.CLOSED;
    }
}
