package com.claimit.entity;

import com.claimit.domain.Enums.PolicyStatus;
import com.claimit.domain.Enums.PolicyType;
import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;
import java.time.LocalDate;

@Entity
@Table(name = "policies")
public class Policy {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "customer_id")
    private Customer customer;
    private String policyNumber;
    @Enumerated(EnumType.STRING) @JdbcTypeCode(SqlTypes.VARCHAR)
    private PolicyType type;
    private LocalDate startDate;
    private LocalDate endDate;
    @Enumerated(EnumType.STRING) @JdbcTypeCode(SqlTypes.VARCHAR)
    private PolicyStatus status = PolicyStatus.ACTIVE;
    private BigDecimal coverageLimit;

    protected Policy() {}

    public Policy(Customer customer, String policyNumber, PolicyType type, LocalDate startDate, LocalDate endDate,
                  BigDecimal coverageLimit) {
        this.customer = customer;
        this.policyNumber = policyNumber;
        this.type = type;
        this.startDate = startDate;
        this.endDate = endDate;
        this.coverageLimit = coverageLimit;
    }

    public Long getId() { return id; }
    public Customer getCustomer() { return customer; }
    public String getPolicyNumber() { return policyNumber; }
    public PolicyType getType() { return type; }
    public LocalDate getStartDate() { return startDate; }
    public LocalDate getEndDate() { return endDate; }
    public PolicyStatus getStatus() { return status; }
    public BigDecimal getCoverageLimit() { return coverageLimit; }
    public void setStatus(PolicyStatus status) { this.status = status; }
}
