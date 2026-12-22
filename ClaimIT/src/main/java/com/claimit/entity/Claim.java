package com.claimit.entity;

import com.claimit.domain.Enums.ClaimStatus;
import com.claimit.domain.Enums.ClaimType;
import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(name = "claims")
public class Claim {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String claimReference;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "customer_id")
    private Customer customer;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "policy_id")
    private Policy policy;
    private LocalDate incidentDate;
    @Enumerated(EnumType.STRING) @JdbcTypeCode(SqlTypes.VARCHAR)
    private ClaimType type;
    private String description;
    private BigDecimal amount;
    @Enumerated(EnumType.STRING) @JdbcTypeCode(SqlTypes.VARCHAR)
    private ClaimStatus status = ClaimStatus.SUBMITTED;
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "assigned_officer_id")
    private User assignedOfficer;
    private Instant submittedAt;
    @Version
    private long version;

    protected Claim() {}

    public Claim(String claimReference, Policy policy, ClaimType type, LocalDate incidentDate, String description,
                 BigDecimal amount, Instant submittedAt) {
        this.claimReference = claimReference;
        this.policy = policy;
        this.customer = policy.getCustomer();
        this.type = type;
        this.incidentDate = incidentDate;
        this.description = description;
        this.amount = amount;
        this.submittedAt = submittedAt;
    }

    public Long getId() { return id; }
    public String getClaimReference() { return claimReference; }
    public Customer getCustomer() { return customer; }
    public Policy getPolicy() { return policy; }
    public LocalDate getIncidentDate() { return incidentDate; }
    public ClaimType getType() { return type; }
    public String getDescription() { return description; }
    public BigDecimal getAmount() { return amount; }
    public ClaimStatus getStatus() { return status; }
    public User getAssignedOfficer() { return assignedOfficer; }
    public Instant getSubmittedAt() { return submittedAt; }
    public void setStatus(ClaimStatus status) { this.status = status; }
    public void setAssignedOfficer(User officer) { this.assignedOfficer = officer; }
}
