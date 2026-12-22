package com.claimit.entity;

import com.claimit.domain.Enums.ClaimStatus;
import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;

@Entity
@Table(name = "claim_status_history")
public class StatusHistory {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private Long claimId;
    @Enumerated(EnumType.STRING) @JdbcTypeCode(SqlTypes.VARCHAR)
    private ClaimStatus oldStatus;
    @Enumerated(EnumType.STRING) @JdbcTypeCode(SqlTypes.VARCHAR)
    private ClaimStatus newStatus;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "changed_by")
    private User changedBy;
    private Instant changedAt;
    private String reason;

    protected StatusHistory() {}

    public StatusHistory(Long claimId, ClaimStatus oldStatus, ClaimStatus newStatus, User changedBy,
                         Instant changedAt, String reason) {
        this.claimId = claimId;
        this.oldStatus = oldStatus;
        this.newStatus = newStatus;
        this.changedBy = changedBy;
        this.changedAt = changedAt;
        this.reason = reason;
    }

    public ClaimStatus getOldStatus() { return oldStatus; }
    public ClaimStatus getNewStatus() { return newStatus; }
    public User getChangedBy() { return changedBy; }
    public Instant getChangedAt() { return changedAt; }
    public String getReason() { return reason; }
}
