package com.claimit.service;

import com.claimit.domain.ClaimWorkflow;
import com.claimit.domain.Enums.ClaimStatus;
import com.claimit.domain.Enums.Role;
import com.claimit.domain.PolicyEligibility;
import com.claimit.entity.*;
import com.claimit.exception.ApiException;
import com.claimit.repository.*;
import com.claimit.security.AppUser;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.LocalDate;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@Transactional
public class ClaimService {
    private static final String ALPHABET = "23456789ABCDEFGHJKLMNPQRSTUVWXYZ";
    private final SecureRandom random = new SecureRandom();

    private final ClaimRepository claims;
    private final CustomerRepository customers;
    private final PolicyRepository policies;
    private final UserRepository users;
    private final StatusHistoryRepository history;
    private final ClaimDocumentRepository documents;
    private final RiskAssessmentRepository assessments;
    private final ClaimNoteRepository notes;
    private final ClaimAccess access;
    private final FraudDetectionService fraud;
    private final AuditService audit;
    private final Clock clock;

    public ClaimService(ClaimRepository claims, CustomerRepository customers, PolicyRepository policies,
                        UserRepository users, StatusHistoryRepository history, ClaimDocumentRepository documents,
                        RiskAssessmentRepository assessments, ClaimNoteRepository notes, ClaimAccess access,
                        FraudDetectionService fraud, AuditService audit, Clock clock) {
        this.claims = claims;
        this.customers = customers;
        this.policies = policies;
        this.users = users;
        this.history = history;
        this.documents = documents;
        this.assessments = assessments;
        this.notes = notes;
        this.access = access;
        this.fraud = fraud;
        this.audit = audit;
        this.clock = clock;
    }

    // READ_COMMITTED: after waiting for the lock, the duplicate check must see the other submission.
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public CustomerClaim submit(AppUser user, NewClaim request) {
        Long customerId = customers.findByUserId(user.id()).orElseThrow(ApiException::notFound).getId();
        customers.lockById(customerId);
        Policy policy = policies.findById(request.policyId())
                .filter(p -> p.getCustomer().getId().equals(customerId))
                .orElseThrow(ApiException::notFound);
        PolicyEligibility.refusalReason(policy.getType(), policy.getStatus(), policy.getStartDate(),
                        policy.getEndDate(), request.type(), request.incidentDate(), LocalDate.now(clock))
                .ifPresent(reason -> { throw ApiException.badRequest(reason); });
        Claim claim = claims.save(new Claim(newReference(), policy, request.type(), request.incidentDate(),
                request.description().trim(), request.amount(), clock.instant()));
        record(claim, null, user.id(), "Claim submitted");
        audit.record(user.id(), "CLAIM_SUBMITTED", "CLAIM", claim.getId(), null);
        fraud.assess(claim, user.id());
        return customerView(claim);
    }

    @Transactional(readOnly = true)
    public PageView<ClaimSummary> ownClaims(AppUser user, int page) {
        Long customerId = customers.findByUserId(user.id()).orElseThrow(ApiException::notFound).getId();
        return page(claims.findByCustomerId(customerId, pageOf(page)), false);
    }

    @Transactional(readOnly = true)
    public PageView<ClaimSummary> queue(AppUser user, ClaimStatus status, String reference, int page) {
        Long officerId = user.role() == Role.OFFICER ? user.id() : null;
        String term = reference == null ? "" : reference.trim().toUpperCase(Locale.ROOT);
        return page(claims.search(officerId, status, term, pageOf(page)), true);
    }

    @Transactional(readOnly = true)
    public CustomerClaim customerClaim(AppUser user, Long id) {
        return customerView(access.require(user, id));
    }

    @Transactional(readOnly = true)
    public StaffClaim staffClaim(AppUser user, Long id) {
        return staffView(user, access.require(user, id));
    }

    public StaffClaim assign(AppUser manager, Long id, Assign request) {
        Claim claim = access.require(manager, id);
        if (ClaimWorkflow.isDecided(claim.getStatus())) {
            throw ApiException.conflict("A decided claim cannot be reassigned.");
        }
        User officer = users.findById(request.officerId())
                .filter(u -> u.getRole() == Role.OFFICER && u.isEnabled())
                .orElseThrow(() -> ApiException.badRequest("Choose an active claims officer."));
        claim.setAssignedOfficer(officer);
        audit.record(manager.id(), "CLAIM_ASSIGNED", "CLAIM", id, "officer=" + officer.getId());
        if (claim.getStatus() == ClaimStatus.SUBMITTED) {
            move(claim, ClaimStatus.UNDER_REVIEW, manager.id(), "Assigned for review");
            fraud.assess(claim, manager.id());
        }
        return staffView(manager, claim);
    }

    /** Records a status change made by staff, including the final decision. */
    public StaffClaim decide(AppUser user, Long id, Decision request) {
        Claim claim = access.require(user, id);
        if (claim.getStatus() == ClaimStatus.SUBMITTED) {
            throw ApiException.conflict("Assign the claim to an officer first.");
        }
        if (!ClaimWorkflow.staffMayMove(user.role(), claim.getStatus(), request.target())) {
            throw ApiException.conflict("You cannot move this claim from " + claim.getStatus()
                    + " to " + request.target() + ".");
        }
        move(claim, request.target(), user.id(), request.reason().trim());
        return staffView(user, claim);
    }

    /** The customer answers a request for information, which returns the claim to review. */
    public CustomerClaim reply(AppUser user, Long id, Reply request) {
        if (user.role() != Role.CUSTOMER) throw ApiException.forbidden("Only the customer can reply.");
        Claim claim = access.require(user, id);
        if (claim.getStatus() != ClaimStatus.MORE_INFO_REQUIRED) {
            throw ApiException.conflict("No information has been requested for this claim.");
        }
        move(claim, ClaimStatus.UNDER_REVIEW, user.id(), request.message().trim());
        fraud.assess(claim, user.id());
        return customerView(claim);
    }

    public AssessmentView reassess(AppUser user, Long id) {
        Claim claim = access.require(user, id);
        if (ClaimWorkflow.isDecided(claim.getStatus())) {
            throw ApiException.conflict("A decided claim cannot be reassessed.");
        }
        return AssessmentView.from(fraud.assess(claim, user.id()));
    }

    public NoteView addNote(AppUser user, Long id, Note request) {
        Claim claim = access.require(user, id);
        ClaimNote note = notes.save(new ClaimNote(claim.getId(), users.getReferenceById(user.id()),
                clock.instant(), request.note().trim()));
        audit.record(user.id(), "NOTE_ADDED", "CLAIM", id, null);
        return new NoteView(user.getUsername(), note.getCreatedAt(), note.getNote());
    }

    private void move(Claim claim, ClaimStatus target, Long actorId, String reason) {
        ClaimStatus old = claim.getStatus();
        claim.setStatus(target);
        record(claim, old, actorId, reason);
        audit.record(actorId, "STATUS_CHANGED", "CLAIM", claim.getId(), old + " -> " + target);
    }

    private void record(Claim claim, ClaimStatus old, Long actorId, String reason) {
        history.save(new StatusHistory(claim.getId(), old, claim.getStatus(), users.getReferenceById(actorId),
                clock.instant(), reason));
    }

    private CustomerClaim customerView(Claim claim) {
        // Escalation is internal: the customer sees it as review, without the reason.
        List<HistoryView> visible = history.findByClaimIdOrderById(claim.getId()).stream()
                .filter(h -> h.getNewStatus() != ClaimStatus.ESCALATED
                        && h.getOldStatus() != ClaimStatus.ESCALATED || isDecisionOrRequest(h.getNewStatus()))
                .map(h -> new HistoryView(h.getNewStatus(), h.getChangedAt(), null, customerReason(h)))
                .toList();
        return new CustomerClaim(summary(claim, false), claim.getPolicy().getPolicyNumber(), claim.getDescription(),
                visible, documentViews(claim));
    }

    private static boolean isDecisionOrRequest(ClaimStatus status) {
        return status == ClaimStatus.APPROVED || status == ClaimStatus.REJECTED
                || status == ClaimStatus.MORE_INFO_REQUIRED;
    }

    /** Customers see reasons for decisions and information requests, and their own messages. */
    private String customerReason(StatusHistory h) {
        boolean ownReply = h.getOldStatus() == ClaimStatus.MORE_INFO_REQUIRED
                && h.getChangedBy().getRole() == Role.CUSTOMER;
        return isDecisionOrRequest(h.getNewStatus()) || ownReply ? h.getReason() : null;
    }

    private StaffClaim staffView(AppUser user, Claim claim) {
        Set<ClaimStatus> allowed = claim.getStatus() == ClaimStatus.SUBMITTED
                ? Set.of()
                : ClaimWorkflow.next(claim.getStatus()).stream()
                .filter(to -> ClaimWorkflow.staffMayMove(user.role(), claim.getStatus(), to))
                .collect(Collectors.toCollection(() -> EnumSet.noneOf(ClaimStatus.class)));
        return new StaffClaim(summary(claim, true), CustomerView.from(claim.getCustomer()),
                PolicyView.from(claim.getPolicy()), claim.getDescription(), allowed,
                history.findByClaimIdOrderById(claim.getId()).stream()
                        .map(h -> new HistoryView(h.getNewStatus(), h.getChangedAt(),
                                h.getChangedBy().getEmail(), h.getReason()))
                        .toList(),
                documentViews(claim),
                assessments.findByClaimIdOrderByIdDesc(claim.getId()).stream().map(AssessmentView::from).toList(),
                notes.findByClaimIdOrderById(claim.getId()).stream().map(NoteView::from).toList());
    }

    private List<DocumentView> documentViews(Claim claim) {
        return documents.findByClaimIdOrderById(claim.getId()).stream().map(DocumentView::from).toList();
    }

    private ClaimSummary summary(Claim c, boolean forStaff) {
        ClaimStatus status = !forStaff && c.getStatus() == ClaimStatus.ESCALATED
                ? ClaimStatus.UNDER_REVIEW : c.getStatus();
        String officer = forStaff && c.getAssignedOfficer() != null ? c.getAssignedOfficer().getEmail() : null;
        return new ClaimSummary(c.getId(), c.getClaimReference(), c.getType(), c.getIncidentDate(), c.getAmount(),
                status, c.getSubmittedAt(), officer);
    }

    private PageView<ClaimSummary> page(Page<Claim> result, boolean forStaff) {
        return new PageView<>(result.getContent().stream().map(c -> summary(c, forStaff)).toList(),
                result.getNumber(), result.getTotalPages(), result.getTotalElements());
    }

    private static PageRequest pageOf(int page) {
        return PageRequest.of(Math.max(page, 0), 20, Sort.by(Sort.Direction.DESC, "id"));
    }

    private String newReference() {
        StringBuilder ref = new StringBuilder("CLM-").append(LocalDate.now(clock).getYear()).append('-');
        for (int i = 0; i < 8; i++) ref.append(ALPHABET.charAt(random.nextInt(ALPHABET.length())));
        return ref.toString();
    }
}
