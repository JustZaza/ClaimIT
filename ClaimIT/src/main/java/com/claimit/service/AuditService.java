package com.claimit.service;

import com.claimit.entity.AuditLog;
import com.claimit.repository.AuditLogRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;

@Service
public class AuditService {
    private final AuditLogRepository logs;
    private final Clock clock;

    public AuditService(AuditLogRepository logs, Clock clock) {
        this.logs = logs;
        this.clock = clock;
    }

    /** Joins the caller's transaction so an action and its audit entry succeed or fail together. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void record(Long actorId, String action, String entityType, Long entityId, String metadata) {
        logs.save(new AuditLog(actorId, action, entityType, entityId, clock.instant(), metadata));
    }
}
