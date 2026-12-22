package com.claimit.domain;

/** Controlled reference values shared by the domain, persistence and API layers. */
public final class Enums {
    private Enums() {}

    public enum Role { CUSTOMER, OFFICER, MANAGER, ADMIN }

    public enum ClaimStatus { SUBMITTED, UNDER_REVIEW, MORE_INFO_REQUIRED, ESCALATED, APPROVED, REJECTED, CLOSED }

    public enum PolicyType { MOTOR, HOME, TRAVEL }

    public enum PolicyStatus { ACTIVE, LAPSED, CANCELLED }

    public enum ClaimType {
        MOTOR_ACCIDENT(PolicyType.MOTOR, DocumentCategory.PHOTO),
        MOTOR_THEFT(PolicyType.MOTOR, DocumentCategory.POLICE_REPORT),
        PROPERTY_DAMAGE(PolicyType.HOME, DocumentCategory.PHOTO),
        HOME_THEFT(PolicyType.HOME, DocumentCategory.POLICE_REPORT),
        BAGGAGE_LOSS(PolicyType.TRAVEL, DocumentCategory.INVOICE),
        TRIP_CANCELLATION(PolicyType.TRAVEL, DocumentCategory.INVOICE);

        private final PolicyType policyType;
        private final DocumentCategory requiredEvidence;

        ClaimType(PolicyType policyType, DocumentCategory requiredEvidence) {
            this.policyType = policyType;
            this.requiredEvidence = requiredEvidence;
        }

        public PolicyType policyType() { return policyType; }

        public DocumentCategory requiredEvidence() { return requiredEvidence; }
    }

    public enum DocumentCategory { PHOTO, POLICE_REPORT, INVOICE, OTHER }

    public enum ReviewStatus { PENDING, ACCEPTED, REJECTED }

    public enum RiskLevel { LOW, MEDIUM, HIGH }

    public enum RuleOutcome { TRIGGERED, NOT_TRIGGERED, NOT_EVALUATED }
}
