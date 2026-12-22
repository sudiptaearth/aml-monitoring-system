package com.fdaml.common.error;

import java.time.Instant;
import java.util.Objects;

/**
 * The single error shape every FD-AML service returns (case study §13).
 *
 * <pre>
 * { "timestamp": "...", "status": 409, "code": "INVALID_CASE_TRANSITION",
 *   "message": "The requested transition is not allowed", "correlationId": "corr-72a91" }
 * </pre>
 *
 * The message must be safe to show a user: never put stack traces, tokens or personal data in it.
 */
public record ErrorResponse(
        Instant timestamp,
        int status,
        String code,
        String message,
        String correlationId) {

    public ErrorResponse {
        Objects.requireNonNull(timestamp, "timestamp");
        Objects.requireNonNull(code, "code");
        Objects.requireNonNull(message, "message");
    }

    public static ErrorResponse of(ErrorCode errorCode, String message, String correlationId) {
        return new ErrorResponse(Instant.now(), errorCode.status(), errorCode.name(), message, correlationId);
    }

    public static ErrorResponse of(ErrorCode errorCode, String correlationId) {
        return of(errorCode, errorCode.defaultMessage(), correlationId);
    }
}
