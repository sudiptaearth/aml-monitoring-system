package com.fdaml.casemgmt.service;

import com.fdaml.casemgmt.entity.CaseFile;
import com.fdaml.casemgmt.entity.EvidenceAccessLog;
import com.fdaml.casemgmt.entity.EvidenceDocument;
import com.fdaml.casemgmt.entity.EvidenceFileVersion;
import com.fdaml.casemgmt.repository.CaseFileRepository;
import com.fdaml.casemgmt.repository.EvidenceDocumentRepository;
import com.fdaml.casemgmt.repository.EvidenceAccessLogRepository;
import com.fdaml.casemgmt.repository.EvidenceFileVersionRepository;
import com.fdaml.casemgmt.rules.CaseAccess;
import com.fdaml.casemgmt.security.Actor;
import com.fdaml.common.error.ApiException;
import com.fdaml.common.error.ErrorCode;
import java.io.IOException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.Instant;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

@Service
public class EvidenceFileService {
    public static final int MAX_FILE_BYTES = 10 * 1024 * 1024;
    private static final Logger log = LoggerFactory.getLogger(EvidenceFileService.class);
    private final CaseFileRepository cases;
    private final EvidenceDocumentRepository documents;
    private final EvidenceFileVersionRepository versions;
    private final EvidenceAccessLogRepository logs;
    private final ObjectProvider<EvidenceObjectStore> storeProvider;
    private final EvidenceAccessRecorder access;
    private final Clock clock;

    public EvidenceFileService(CaseFileRepository cases, EvidenceDocumentRepository documents,
                               EvidenceFileVersionRepository versions, EvidenceAccessLogRepository logs,
                               ObjectProvider<EvidenceObjectStore> storeProvider,
                               EvidenceAccessRecorder access, Clock clock) {
        this.cases = cases;
        this.documents = documents;
        this.versions = versions;
        this.logs = logs;
        this.storeProvider = storeProvider;
        this.access = access;
        this.clock = clock;
    }

    public record FileVersion(int version, String fileName, String sha256, long sizeBytes,
                              String uploadedBy, Instant uploadedAt) {
        static FileVersion from(EvidenceFileVersion v) {
            return new FileVersion(v.getVersionNumber(), v.getFileName(), v.getSha256(), v.getSizeBytes(),
                    v.getUploadedByName(), v.getUploadedAt());
        }
    }

    public record Document(long id, String classification, List<FileVersion> versions) {}
    public record Download(String fileName, byte[] bytes) {}

    @Transactional(readOnly = true)
    public List<Document> list(Actor actor, String caseId) {
        CaseFile c = visibleCase(actor, caseId, null, null, "LIST");
        List<Document> result = documents.findByCaseRefOrderById(c.getId()).stream()
                .map(d -> new Document(d.getId(), d.getClassification(),
                        versions.findByDocumentRefOrderByVersionNumberAsc(d.getId()).stream()
                                .map(FileVersion::from).toList())).toList();
        access.record(actor, caseId, null, null, "LIST", "SUCCESS");
        return result;
    }

    @Transactional
    public Document upload(Actor actor, String caseId, Long documentId, long caseVersion, MultipartFile file) {
        CaseFile c = visibleCase(actor, caseId, documentId, null, "UPLOAD");
        if (!CaseAccess.canAddEvidence(actor, c)) {
            access.record(actor, caseId, documentId, null, "UPLOAD", "DENIED");
            throw new ApiException(ErrorCode.FORBIDDEN);
        }
        if (c.getVersion() != caseVersion) {
            throw new ApiException(ErrorCode.CONFLICT, "The case was changed by someone else. Reload and try again");
        }
        String fileName = safeFileName(file.getOriginalFilename());
        if (file.isEmpty() || file.getSize() > MAX_FILE_BYTES) {
            throw new ApiException(ErrorCode.VALIDATION_FAILED, "File must be between 1 byte and 10 MiB");
        }
        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (IOException ex) {
            throw new ApiException(ErrorCode.VALIDATION_FAILED, "Could not read the uploaded file");
        }
        if (bytes.length == 0 || bytes.length > MAX_FILE_BYTES) {
            throw new ApiException(ErrorCode.VALIDATION_FAILED, "File must be between 1 byte and 10 MiB");
        }
        EvidenceObjectStore store = store();
        EvidenceDocument doc = documentId == null
                ? documents.saveAndFlush(new EvidenceDocument(c.getId(), actor.userId(), clock.instant()))
                : documents.lockByIdAndCaseRef(documentId, c.getId())
                        .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND));
        int next = versions.findTopByDocumentRefOrderByVersionNumberDesc(doc.getId())
                .map(v -> v.getVersionNumber() + 1).orElse(1);
        String key = "evidence/" + UUID.randomUUID();
        store.put(key, bytes);
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                if (status == STATUS_ROLLED_BACK) {
                    try {
                        store.delete(key);
                    } catch (ApiException ex) {
                        log.error("Failed to remove an uncommitted evidence object; reconciliation is required");
                    }
                } else if (status == STATUS_UNKNOWN) {
                    log.error("Evidence transaction outcome is unknown; reconciliation is required");
                }
            }
        });
        EvidenceFileVersion version = versions.save(new EvidenceFileVersion(doc.getId(), next, fileName, key,
                sha256(bytes), bytes.length, actor.userId(), actor.name(), clock.instant()));
        c.touch(clock.instant());
        cases.saveAndFlush(c);
        logs.save(new EvidenceAccessLog(caseId, doc.getId(), next, actor.userId(), "UPLOAD", "SUCCESS",
                clock.instant()));
        versions.flush();
        return new Document(doc.getId(), doc.getClassification(), List.of(FileVersion.from(version)));
    }

    @Transactional(readOnly = true)
    public Download download(Actor actor, String caseId, long documentId, int versionNumber) {
        CaseFile c = visibleCase(actor, caseId, documentId, versionNumber, "DOWNLOAD");
        EvidenceDocument doc = documents.findByIdAndCaseRef(documentId, c.getId())
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND));
        EvidenceFileVersion version = versions.findByDocumentRefAndVersionNumber(doc.getId(), versionNumber)
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND));
        byte[] bytes = store().get(version.getObjectKey(), MAX_FILE_BYTES);
        if (bytes.length != version.getSizeBytes() || !sha256(bytes).equals(version.getSha256())) {
            access.record(actor, caseId, documentId, versionNumber, "DOWNLOAD", "INTEGRITY_FAILED");
            throw new ApiException(ErrorCode.INTERNAL_ERROR, "Evidence integrity verification failed");
        }
        access.record(actor, caseId, documentId, versionNumber, "DOWNLOAD", "SUCCESS");
        return new Download(version.getFileName(), bytes);
    }

    private CaseFile visibleCase(Actor actor, String caseId, Long documentId, Integer version, String action) {
        if (caseId.length() > 40) throw new ApiException(ErrorCode.NOT_FOUND);
        CaseFile c = cases.findByCaseId(caseId).orElse(null);
        if (c == null || !CaseAccess.canView(actor, c)) {
            access.record(actor, caseId, documentId, version, action, "DENIED");
            throw new ApiException(ErrorCode.NOT_FOUND);
        }
        return c;
    }

    private EvidenceObjectStore store() {
        EvidenceObjectStore store = storeProvider.getIfAvailable();
        if (store == null) throw new ApiException(ErrorCode.DEPENDENCY_UNAVAILABLE, "Evidence storage is not enabled");
        return store;
    }

    private static String safeFileName(String name) {
        if (name == null || name.isBlank() || name.length() > 255 || name.equals(".") || name.equals("..")
                || name.contains("/") || name.contains("\\") || name.chars().anyMatch(Character::isISOControl)) {
            throw new ApiException(ErrorCode.VALIDATION_FAILED, "Invalid file name");
        }
        return name;
    }

    private static String sha256(byte[] bytes) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 is unavailable", ex);
        }
    }
}
