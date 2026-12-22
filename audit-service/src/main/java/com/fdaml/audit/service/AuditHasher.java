package com.fdaml.audit.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.HexFormat;

/** Computes the chain hash: SHA-256 over the previous hash and the record's canonical fields. */
public final class AuditHasher {

    public static final String GENESIS = "0".repeat(64);

    private AuditHasher() {
    }

    public static String hash(String previousHash, String auditEventId, String actorId, String actorRole,
                              String action, String entityType, String entityId, String outcome, String reasonCode,
                              String correlationId, Instant eventTime) {
        String canonical = String.join("|", previousHash, auditEventId, nz(actorId), nz(actorRole), nz(action),
                nz(entityType), nz(entityId), nz(outcome), nz(reasonCode), nz(correlationId),
                eventTime.toString());
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(canonical.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 not available", e);
        }
    }

    private static String nz(String value) {
        return value == null ? "" : value;
    }
}
