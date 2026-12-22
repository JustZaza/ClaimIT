package com.claimit.entity;

import com.claimit.domain.Enums.RuleOutcome;
import com.claimit.domain.Risk;
import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "risk_assessment_rules")
public class RiskRuleRecord {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String ruleCode;
    @Enumerated(EnumType.STRING) @JdbcTypeCode(SqlTypes.VARCHAR)
    private RuleOutcome outcome;
    private int points;
    private String explanation;

    protected RiskRuleRecord() {}

    RiskRuleRecord(Risk.RuleResult result) {
        this.ruleCode = result.code();
        this.outcome = result.outcome();
        this.points = result.points();
        this.explanation = result.explanation();
    }

    public String getRuleCode() { return ruleCode; }
    public RuleOutcome getOutcome() { return outcome; }
    public int getPoints() { return points; }
    public String getExplanation() { return explanation; }
}
