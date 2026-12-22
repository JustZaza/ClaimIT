package com.claimit.service;

import com.claimit.entity.Claim;
import com.claimit.exception.ApiException;
import com.claimit.repository.ClaimRepository;
import com.claimit.security.AppUser;
import org.springframework.stereotype.Component;

/**
 * The single place that decides who can see a claim: the customer who owns it, the officer it is
 * assigned to, or a manager. Everyone else gets "not found".
 */
@Component
public class ClaimAccess {
    private final ClaimRepository claims;

    public ClaimAccess(ClaimRepository claims) {
        this.claims = claims;
    }

    public Claim require(AppUser user, Long claimId) {
        Claim claim = claims.findById(claimId).orElseThrow(ApiException::notFound);
        boolean allowed = switch (user.role()) {
            case CUSTOMER -> claim.getCustomer().getUserId() != null
                    && claim.getCustomer().getUserId().equals(user.id());
            case OFFICER -> claim.getAssignedOfficer() != null
                    && claim.getAssignedOfficer().getId().equals(user.id());
            case MANAGER -> true;
            case ADMIN -> false;
        };
        if (!allowed) throw ApiException.notFound();
        return claim;
    }
}
