package com.claimit.repository;

import com.claimit.entity.ClaimDocument;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ClaimDocumentRepository extends JpaRepository<ClaimDocument, Long> {
    List<ClaimDocument> findByClaimIdOrderById(Long claimId);
    long countByClaimId(Long claimId);
}
