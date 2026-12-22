package com.claimit.dto;

import com.claimit.domain.Enums.*;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Request and response bodies. JPA entities are never returned directly. */
public final class Dtos {
    private Dtos() {}

    // Requests

    public record Register(@NotBlank @Email @Size(max = 190) String email,
                           @NotBlank @Size(min = 10, max = 64) String password,
                           @NotBlank @Size(max = 120) String name,
                           @Size(max = 30) String phone) {}

    public record NewCustomer(@NotBlank @Size(max = 120) String name,
                              @NotBlank @Email @Size(max = 190) String email,
                              @Size(max = 30) String phone) {}

    public record NewPolicy(@NotNull Long customerId,
                            @NotBlank @Size(max = 30) String policyNumber,
                            @NotNull PolicyType type,
                            @NotNull LocalDate startDate,
                            @NotNull LocalDate endDate,
                            @NotNull @Positive @Digits(integer = 12, fraction = 2) BigDecimal coverageLimit) {}

    public record PolicyStatusChange(@NotNull PolicyStatus status) {}

    public record NewStaff(@NotBlank @Email @Size(max = 190) String email,
                           @NotBlank @Size(min = 10, max = 64) String password,
                           @NotNull Role role) {}

    public record StaffChange(@NotNull Role role, @NotNull Boolean enabled) {}

    public record NewClaim(@NotNull Long policyId,
                           @NotNull ClaimType type,
                           @NotNull LocalDate incidentDate,
                           @NotBlank @Size(max = 2000) String description,
                           @NotNull @Positive @Digits(integer = 12, fraction = 2) BigDecimal amount) {}

    public record Assign(@NotNull Long officerId) {}

    /** target is the status to move to. */
    public record Decision(@NotNull ClaimStatus target, @NotBlank @Size(max = 1000) String reason) {}

    public record Reply(@NotBlank @Size(max = 1000) String message) {}

    public record Note(@NotBlank @Size(max = 2000) String note) {}

    public record Review(@NotNull ReviewStatus status) {}

    // Responses

    public record Me(Long userId, String email, Role role, String name) {}

    public record UserView(Long id, String email, Role role, boolean enabled) {
        public static UserView from(User u) {
            return new UserView(u.getId(), u.getEmail(), u.getRole(), u.isEnabled());
        }
    }

    public record CustomerView(Long id, String name, String email, String phone) {
        public static CustomerView from(Customer c) {
            return new CustomerView(c.getId(), c.getName(), c.getEmail(), c.getPhone());
        }
    }

    public record PolicyView(Long id, String policyNumber, PolicyType type, LocalDate startDate, LocalDate endDate,
                             PolicyStatus status, BigDecimal coverageLimit) {
        public static PolicyView from(Policy p) {
            return new PolicyView(p.getId(), p.getPolicyNumber(), p.getType(), p.getStartDate(), p.getEndDate(),
                    p.getStatus(), p.getCoverageLimit());
        }
    }

    public record ClaimSummary(Long id, String reference, ClaimType type, LocalDate incidentDate, BigDecimal amount,
                               ClaimStatus status, Instant submittedAt, String officer) {}

    public record HistoryView(ClaimStatus status, Instant at, String by, String reason) {}

    public record DocumentView(Long id, String name, DocumentCategory category, ReviewStatus reviewStatus,
                               Instant uploadedAt) {
        public static DocumentView from(ClaimDocument d) {
            return new DocumentView(d.getId(), d.getOriginalName(), d.getCategory(), d.getReviewStatus(),
                    d.getUploadedAt());
        }
    }

    public record NoteView(String author, Instant at, String note) {
        public static NoteView from(ClaimNote n) {
            return new NoteView(n.getAuthor().getEmail(), n.getCreatedAt(), n.getNote());
        }
    }

    public record RuleView(String code, RuleOutcome outcome, int points, String explanation) {}

    public record AssessmentView(Long id, int score, RiskLevel level, String rulesetVersion, Instant assessedAt,
                                 List<RuleView> rules) {
        public static AssessmentView from(RiskAssessment a) {
            return new AssessmentView(a.getId(), a.getScore(), a.getRiskLevel(), a.getRulesetVersion(),
                    a.getAssessedAt(), a.getRules().stream()
                    .map(r -> new RuleView(r.getRuleCode(), r.getOutcome(), r.getPoints(), r.getExplanation()))
                    .toList());
        }
    }

    /** What a customer may see: no officer, risk data or internal notes. */
    public record CustomerClaim(ClaimSummary claim, String policyNumber, String description,
                                List<HistoryView> history, List<DocumentView> documents) {}

    /** allowedTargets lists the status changes this caller may make now. */
    public record StaffClaim(ClaimSummary claim, CustomerView customer, PolicyView policy, String description,
                             Set<ClaimStatus> allowedTargets, List<HistoryView> history,
                             List<DocumentView> documents, List<AssessmentView> assessments, List<NoteView> notes) {}

    public record PageView<T>(List<T> items, int page, int totalPages, long total) {}

    public record Dashboard(Map<ClaimStatus, Long> byStatus, Map<RiskLevel, Long> byRiskLevel, long totalClaims,
                            BigDecimal totalRequested, Double averageDaysToDecision) {}
}
