package com.claimit.repository;

import com.claimit.domain.Enums.ClaimStatus;
import com.claimit.entity.Claim;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface ClaimRepository extends JpaRepository<Claim, Long> {
    Page<Claim> findByCustomerId(Long customerId, Pageable pageable);

    /** officerId limits the queue to one officer; reference must be upper case, "" matches everything. */
    @Query("""
            select c from Claim c
            where (:officerId is null or c.assignedOfficer.id = :officerId)
              and (:status is null or c.status = :status)
              and c.claimReference like concat('%', :reference, '%')
            """)
    Page<Claim> search(Long officerId, ClaimStatus status, String reference, Pageable pageable);

    /** Claims by the same customer submitted before this one. */
    @Query("select c from Claim c where c.customer.id = :customerId and c.id < :claimId")
    List<Claim> findEarlier(Long customerId, Long claimId);

    @Query("select c.status, count(c), sum(c.amount) from Claim c group by c.status")
    List<Object[]> totalsByStatus();
}
