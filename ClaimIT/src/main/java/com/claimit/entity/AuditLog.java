package com.claimit.entity;

import jakarta.persistence.*;

import java.time.Instant;

@Entity
@Table(name = "audit_logs")
public class AuditLog {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private Long actorUserId;
    private String action;
    private String entityType;
    private Long entityId;
    private Instant occurredAt;
    private String metadata;

    protected AuditLog() {}

    public AuditLog(Long actorUserId, String action, String entityType, Long entityId, Instant occurredAt,
                    String metadata) {
        this.actorUserId = actorUserId;
        this.action = action;
        this.entityType = entityType;
        this.entityId = entityId;
        this.occurredAt = occurredAt;
        this.metadata = metadata;
    }
}
