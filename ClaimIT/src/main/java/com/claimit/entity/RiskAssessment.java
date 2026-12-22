package com.claimit.entity;

import com.claimit.domain.Enums.RiskLevel;
import com.claimit.domain.Risk;
import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/** Immutable once saved: a rerun creates a new row. */
@Entity
@Table(name = "risk_assessments")
public class RiskAssessment {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private Long claimId;
    private int score;
    @Enumerated(EnumType.STRING) @JdbcTypeCode(SqlTypes.VARCHAR)
    private RiskLevel riskLevel;
    private Instant assessedAt;
    private String rulesetVersion;
    @OneToMany(cascade = CascadeType.ALL)
    @JoinColumn(name = "assessment_id", nullable = false, updatable = false)
    @OrderBy("id")
    private List<RiskRuleRecord> rules = new ArrayList<>();

    protected RiskAssessment() {}

    public RiskAssessment(Long claimId, Risk.Assessment result, Instant assessedAt) {
        this.claimId = claimId;
        this.score = result.score();
        this.riskLevel = result.level();
        this.rulesetVersion = result.rulesetVersion();
        this.assessedAt = assessedAt;
        result.results().forEach(r -> rules.add(new RiskRuleRecord(r)));
    }

    public Long getId() { return id; }
    public int getScore() { return score; }
    public RiskLevel getRiskLevel() { return riskLevel; }
    public Instant getAssessedAt() { return assessedAt; }
    public String getRulesetVersion() { return rulesetVersion; }
    public List<RiskRuleRecord> getRules() { return rules; }
}
