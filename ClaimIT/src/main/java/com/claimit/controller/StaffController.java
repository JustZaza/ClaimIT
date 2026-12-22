package com.claimit.controller;

import com.claimit.domain.Enums.ClaimStatus;
import com.claimit.security.AppUser;
import com.claimit.service.ClaimService;
import com.claimit.service.DocumentService;
import com.claimit.service.RecordsService;
import com.claimit.service.ReportingService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** Role rules for these paths are in SecurityConfig; claim-level checks are in ClaimAccess. */
@RestController
@RequestMapping("/api")
public class StaffController {
    private final ClaimService claims;
    private final DocumentService documents;
    private final RecordsService records;
    private final ReportingService reporting;

    public StaffController(ClaimService claims, DocumentService documents, RecordsService records,
                           ReportingService reporting) {
        this.claims = claims;
        this.documents = documents;
        this.records = records;
        this.reporting = reporting;
    }

    @GetMapping("/staff/claims")
    PageView<ClaimSummary> queue(@AuthenticationPrincipal AppUser user,
                                 @RequestParam(name = "status", required = false) ClaimStatus status,
                                 @RequestParam(name = "reference", required = false) String reference,
                                 @RequestParam(name = "page", defaultValue = "0") int page) {
        return claims.queue(user, status, reference, page);
    }

    @GetMapping("/staff/claims/{id}")
    StaffClaim claim(@AuthenticationPrincipal AppUser user, @PathVariable("id") Long id) {
        return claims.staffClaim(user, id);
    }

    @PatchMapping("/staff/claims/{id}/assign")
    StaffClaim assign(@AuthenticationPrincipal AppUser user, @PathVariable("id") Long id,
                      @Valid @RequestBody Assign request) {
        return claims.assign(user, id, request);
    }

    @PostMapping("/staff/claims/{id}/assess-risk")
    AssessmentView assess(@AuthenticationPrincipal AppUser user, @PathVariable("id") Long id) {
        return claims.reassess(user, id);
    }

    @PostMapping("/staff/claims/{id}/decision")
    StaffClaim decide(@AuthenticationPrincipal AppUser user, @PathVariable("id") Long id,
                      @Valid @RequestBody Decision request) {
        return claims.decide(user, id, request);
    }

    @PostMapping("/staff/claims/{id}/notes")
    @ResponseStatus(HttpStatus.CREATED)
    NoteView note(@AuthenticationPrincipal AppUser user, @PathVariable("id") Long id,
                  @Valid @RequestBody Note request) {
        return claims.addNote(user, id, request);
    }

    @PatchMapping("/staff/claims/{id}/documents/{documentId}")
    DocumentView review(@AuthenticationPrincipal AppUser user, @PathVariable("id") Long id,
                        @PathVariable("documentId") Long documentId, @Valid @RequestBody Review request) {
        return documents.review(user, id, documentId, request);
    }

    @GetMapping("/staff/dashboard")
    Dashboard dashboard() {
        return reporting.dashboard();
    }

    @GetMapping("/staff/officers")
    List<UserView> officers() {
        return records.officers();
    }

    @GetMapping("/staff/records/customers")
    PageView<CustomerView> customers(@RequestParam(name = "page", defaultValue = "0") int page) {
        return records.customers(page);
    }

    @PostMapping("/staff/records/customers")
    @ResponseStatus(HttpStatus.CREATED)
    CustomerView createCustomer(@AuthenticationPrincipal AppUser user, @Valid @RequestBody NewCustomer request) {
        return records.createCustomer(user, request);
    }

    @PatchMapping("/staff/records/customers/{id}")
    CustomerView updateCustomer(@AuthenticationPrincipal AppUser user, @PathVariable("id") Long id,
                                @Valid @RequestBody NewCustomer request) {
        return records.updateCustomer(user, id, request);
    }

    @GetMapping("/staff/records/customers/{id}/policies")
    List<PolicyView> policies(@PathVariable("id") Long id) {
        return records.policiesOfCustomer(id);
    }

    @PostMapping("/staff/records/policies")
    @ResponseStatus(HttpStatus.CREATED)
    PolicyView createPolicy(@AuthenticationPrincipal AppUser user, @Valid @RequestBody NewPolicy request) {
        return records.createPolicy(user, request);
    }

    @PatchMapping("/staff/records/policies/{id}")
    PolicyView policyStatus(@AuthenticationPrincipal AppUser user, @PathVariable("id") Long id,
                            @Valid @RequestBody PolicyStatusChange request) {
        return records.changePolicyStatus(user, id, request);
    }

    @GetMapping("/admin/staff")
    List<UserView> staff() {
        return records.staff();
    }

    @PostMapping("/admin/staff")
    @ResponseStatus(HttpStatus.CREATED)
    UserView createStaff(@AuthenticationPrincipal AppUser user, @Valid @RequestBody NewStaff request) {
        return records.createStaff(user, request);
    }

    @PatchMapping("/admin/staff/{id}")
    UserView changeStaff(@AuthenticationPrincipal AppUser user, @PathVariable("id") Long id,
                         @Valid @RequestBody StaffChange request) {
        return records.changeStaff(user, id, request);
    }
}
