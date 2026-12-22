package com.claimit.entity;

import jakarta.persistence.*;

import java.time.Instant;

/** Staff-only investigation findings. */
@Entity
@Table(name = "claim_notes")
public class ClaimNote {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private Long claimId;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "author_id")
    private User author;
    private Instant createdAt;
    private String note;

    protected ClaimNote() {}

    public ClaimNote(Long claimId, User author, Instant createdAt, String note) {
        this.claimId = claimId;
        this.author = author;
        this.createdAt = createdAt;
        this.note = note;
    }

    public User getAuthor() { return author; }
    public Instant getCreatedAt() { return createdAt; }
    public String getNote() { return note; }
}
