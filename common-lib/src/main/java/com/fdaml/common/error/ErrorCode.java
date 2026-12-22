package com.fdaml.common.error;

/**
 * Platform-wide error codes and the HTTP status each maps to (case study §13).
 *
 * <ul>
 *   <li>401 unauthenticated</li>
 *   <li>403 forbidden action</li>
 *   <li>404 missing or intentionally concealed resource</li>
 *   <li>409 state conflict</li>
 *   <li>422 valid request that breaks a business rule</li>
 * </ul>
 *
 * Services add domain-specific codes here as they are built, so the frontend has one list to map.
 */
public enum ErrorCode {

    VALIDATION_FAILED(400, "The request is not valid"),
    UNAUTHENTICATED(401, "Authentication is required"),
    INVALID_CREDENTIALS(401, "The username or password is incorrect, or the account is locked"),
    CSRF_TOKEN_INVALID(403, "The request could not be verified. Reload the page and try again"),
    FORBIDDEN(403, "You are not permitted to perform this action"),
    NOT_FOUND(404, "The requested resource was not found"),
    METHOD_NOT_ALLOWED(405, "This operation is not supported"),
    CONFLICT(409, "The request conflicts with the current state"),
    DUPLICATE_EVENT(409, "This event has already been received"),
    INVALID_CASE_TRANSITION(409, "The requested transition is not allowed"),
    BUSINESS_RULE_VIOLATION(422, "The request violates a business rule"),
    RATE_LIMITED(429, "Too many requests"),
    INTERNAL_ERROR(500, "An unexpected error occurred"),
    DEPENDENCY_UNAVAILABLE(503, "A dependent service is unavailable");

    private final int status;
    private final String defaultMessage;

    ErrorCode(int status, String defaultMessage) {
        this.status = status;
        this.defaultMessage = defaultMessage;
    }

    public int status() {
        return status;
    }

    public String defaultMessage() {
        return defaultMessage;
    }
}
