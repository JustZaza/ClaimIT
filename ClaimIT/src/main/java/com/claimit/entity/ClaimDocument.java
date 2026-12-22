package com.claimit.entity;

import com.claimit.domain.Enums.DocumentCategory;
import com.claimit.domain.Enums.ReviewStatus;
import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;

@Entity
@Table(name = "claim_documents")
public class ClaimDocument {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private Long claimId;
    private String storageKey;
    private String originalName;
    private String contentType;
    @Enumerated(EnumType.STRING) @JdbcTypeCode(SqlTypes.VARCHAR)
    private DocumentCategory category;
    private Instant uploadedAt;
    @Enumerated(EnumType.STRING) @JdbcTypeCode(SqlTypes.VARCHAR)
    private ReviewStatus reviewStatus = ReviewStatus.PENDING;

    protected ClaimDocument() {}

    public ClaimDocument(Long claimId, String storageKey, String originalName, String contentType,
                         DocumentCategory category, Instant uploadedAt) {
        this.claimId = claimId;
        this.storageKey = storageKey;
        this.originalName = originalName;
        this.contentType = contentType;
        this.category = category;
        this.uploadedAt = uploadedAt;
    }

    public Long getId() { return id; }
    public Long getClaimId() { return claimId; }
    public String getStorageKey() { return storageKey; }
    public String getOriginalName() { return originalName; }
    public String getContentType() { return contentType; }
    public DocumentCategory getCategory() { return category; }
    public Instant getUploadedAt() { return uploadedAt; }
    public ReviewStatus getReviewStatus() { return reviewStatus; }
    public void setReviewStatus(ReviewStatus reviewStatus) { this.reviewStatus = reviewStatus; }
}
