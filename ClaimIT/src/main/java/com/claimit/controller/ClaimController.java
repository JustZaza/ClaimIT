package com.claimit.controller;

import com.claimit.domain.Enums.DocumentCategory;
import com.claimit.security.AppUser;
import com.claimit.service.ClaimService;
import com.claimit.service.DocumentService;
import com.claimit.service.RecordsService;
import jakarta.validation.Valid;
import org.springframework.core.io.Resource;
import org.springframework.http.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.nio.charset.StandardCharsets;
import java.util.List;

/** Customer endpoints, plus document endpoints shared with the assigned officer and managers. */
@RestController
@RequestMapping("/api")
public class ClaimController {
    private final ClaimService claims;
    private final DocumentService documents;
    private final RecordsService records;

    public ClaimController(ClaimService claims, DocumentService documents, RecordsService records) {
        this.claims = claims;
        this.documents = documents;
        this.records = records;
    }

    @GetMapping("/policies/me")
    List<PolicyView> policies(@AuthenticationPrincipal AppUser user) {
        return records.ownPolicies(user);
    }

    @PostMapping("/claims")
    @ResponseStatus(HttpStatus.CREATED)
    CustomerClaim submit(@AuthenticationPrincipal AppUser user, @Valid @RequestBody NewClaim request) {
        return claims.submit(user, request);
    }

    @GetMapping("/claims/me")
    PageView<ClaimSummary> mine(@AuthenticationPrincipal AppUser user,
                                @RequestParam(name = "page", defaultValue = "0") int page) {
        return claims.ownClaims(user, page);
    }

    /** Staff receive the fuller view from /api/staff/claims/{id}. */
    @GetMapping("/claims/{id}")
    Object view(@AuthenticationPrincipal AppUser user, @PathVariable("id") Long id) {
        return switch (user.role()) {
            case CUSTOMER -> claims.customerClaim(user, id);
            default -> claims.staffClaim(user, id);
        };
    }

    @PostMapping("/claims/{id}/reply")
    CustomerClaim reply(@AuthenticationPrincipal AppUser user, @PathVariable("id") Long id,
                        @Valid @RequestBody Reply request) {
        return claims.reply(user, id, request);
    }

    @PostMapping(value = "/claims/{id}/documents", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    DocumentView upload(@AuthenticationPrincipal AppUser user, @PathVariable("id") Long id,
                        @RequestParam("category") DocumentCategory category,
                        @RequestParam("file") MultipartFile file) {
        return documents.upload(user, id, category, file);
    }

    @GetMapping("/claims/{id}/documents/{documentId}")
    ResponseEntity<Resource> download(@AuthenticationPrincipal AppUser user, @PathVariable("id") Long id,
                                      @PathVariable("documentId") Long documentId) {
        var file = documents.download(user, id, documentId);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(file.contentType()))
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename(file.name(), StandardCharsets.UTF_8).build().toString())
                .body(file.resource());
    }
}
