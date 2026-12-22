package com.claimit.repository;

import com.claimit.entity.Policy;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface PolicyRepository extends JpaRepository<Policy, Long> {
    List<Policy> findByCustomerIdOrderByPolicyNumber(Long customerId);
    boolean existsByPolicyNumber(String policyNumber);
}
