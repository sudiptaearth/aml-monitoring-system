package com.fdaml.common.error;

/**
 * Base exception that a service's global handler turns into an {@link ErrorResponse}.
 * The message is returned to the caller, so keep it free of personal data.
 */
public class ApiException extends RuntimeException {

    private final ErrorCode errorCode;

    public ApiException(ErrorCode errorCode) {
        this(errorCode, errorCode.defaultMessage());
    }

    public ApiException(ErrorCode errorCode, String message) {
        super(message);
        this.errorCode = errorCode;
    }

    public ErrorCode errorCode() {
        return errorCode;
    }
}
