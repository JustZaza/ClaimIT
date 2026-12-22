package com.claimit.service;

import com.claimit.domain.ClaimWorkflow;
import com.claimit.domain.Enums.DocumentCategory;
import com.claimit.dto.Dtos.DocumentView;
import com.claimit.dto.Dtos.Review;
import com.claimit.entity.Claim;
import com.claimit.entity.ClaimDocument;
import com.claimit.exception.ApiException;
import com.claimit.repository.ClaimDocumentRepository;
import com.claimit.security.AppUser;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.util.UUID;

/** Files live outside the web root under random names; the database keeps only the metadata. */
@Service
@Transactional
public class DocumentService {
    private static final long MAX_BYTES = 5 * 1024 * 1024;
    private static final int MAX_PER_CLAIM = 10;

    public record Download(Resource resource, String name, String contentType) {}

    private final ClaimDocumentRepository documents;
    private final ClaimAccess access;
    private final AuditService audit;
    private final Clock clock;
    private final Path root;

    public DocumentService(ClaimDocumentRepository documents, ClaimAccess access, AuditService audit, Clock clock,
                           @Value("${insureflow.storage-dir}") String storageDir) {
        this.documents = documents;
        this.access = access;
        this.audit = audit;
        this.clock = clock;
        this.root = Path.of(storageDir).toAbsolutePath().normalize();
    }

    public DocumentView upload(AppUser user, Long claimId, DocumentCategory category, MultipartFile file) {
        Claim claim = access.require(user, claimId);
        if (ClaimWorkflow.isDecided(claim.getStatus())) {
            throw ApiException.conflict("Documents cannot be added to a decided claim.");
        }
        if (documents.countByClaimId(claimId) >= MAX_PER_CLAIM) {
            throw ApiException.conflict("This claim already has the maximum of " + MAX_PER_CLAIM + " documents.");
        }
        if (file.isEmpty() || file.getSize() > MAX_BYTES) {
            throw ApiException.badRequest("The file must be between 1 byte and 5 MB.");
        }
        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        String name = cleanName(file.getOriginalFilename());
        String type = detectType(name, bytes);
        String key = UUID.randomUUID().toString();
        store(key, bytes);
        ClaimDocument saved = documents.save(
                new ClaimDocument(claimId, key, name, type, category, clock.instant()));
        audit.record(user.id(), "DOCUMENT_UPLOADED", "CLAIM", claimId, "document=" + saved.getId());
        return DocumentView.from(saved);
    }

    public Download download(AppUser user, Long claimId, Long documentId) {
        access.require(user, claimId);
        ClaimDocument d = find(claimId, documentId);
        Path path = root.resolve(d.getStorageKey());
        if (!Files.exists(path)) throw ApiException.notFound();
        audit.record(user.id(), "DOCUMENT_DOWNLOADED", "CLAIM", claimId, "document=" + documentId);
        return new Download(new FileSystemResource(path), d.getOriginalName(), d.getContentType());
    }

    public DocumentView review(AppUser user, Long claimId, Long documentId, Review review) {
        Claim claim = access.require(user, claimId);
        if (ClaimWorkflow.isDecided(claim.getStatus())) {
            throw ApiException.conflict("Documents on a decided claim cannot be changed.");
        }
        ClaimDocument d = find(claimId, documentId);
        d.setReviewStatus(review.status());
        audit.record(user.id(), "DOCUMENT_REVIEWED", "CLAIM", claimId,
                "document=" + documentId + " " + review.status());
        return DocumentView.from(d);
    }

    private ClaimDocument find(Long claimId, Long documentId) {
        return documents.findById(documentId).filter(d -> d.getClaimId().equals(claimId))
                .orElseThrow(ApiException::notFound);
    }

    private void store(String key, byte[] bytes) {
        Path path = root.resolve(key);
        try {
            Files.createDirectories(root);
            Files.write(path, bytes);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        // Remove the file if the database transaction does not commit.
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                if (status != STATUS_COMMITTED) path.toFile().delete();
            }
        });
    }

    private static String cleanName(String original) {
        String name = original == null ? "" : original.replace('\\', '/');
        name = name.substring(name.lastIndexOf('/') + 1).replaceAll("[^\\p{L}\\p{N} ._-]", "_");
        if (name.isBlank()) name = "document";
        return name.length() > 160 ? name.substring(name.length() - 160) : name;
    }

    /** The extension and the file's first bytes must agree; the browser's content type is not trusted. */
    private static String detectType(String name, byte[] b) {
        String lower = name.toLowerCase(java.util.Locale.ROOT);
        if (lower.endsWith(".pdf") && starts(b, '%', 'P', 'D', 'F', '-')) return "application/pdf";
        if (lower.endsWith(".png") && starts(b, 0x89, 'P', 'N', 'G')) return "image/png";
        if ((lower.endsWith(".jpg") || lower.endsWith(".jpeg")) && starts(b, 0xFF, 0xD8, 0xFF)) return "image/jpeg";
        throw ApiException.badRequest("Only genuine PDF, PNG and JPEG files are accepted.");
    }

    private static boolean starts(byte[] bytes, int... prefix) {
        if (bytes.length < prefix.length) return false;
        for (int i = 0; i < prefix.length; i++) {
            if ((bytes[i] & 0xFF) != prefix[i]) return false;
        }
        return true;
    }
}
