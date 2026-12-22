package com.fdaml.common.error;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class ErrorResponseTest {

    @Test
    void buildsFromErrorCodeWithItsStatusAndDefaultMessage() {
        ErrorResponse response = ErrorResponse.of(ErrorCode.INVALID_CASE_TRANSITION, "corr-72a91");

        assertThat(response.status()).isEqualTo(409);
        assertThat(response.code()).isEqualTo("INVALID_CASE_TRANSITION");
        assertThat(response.message()).isEqualTo("The requested transition is not allowed");
        assertThat(response.correlationId()).isEqualTo("corr-72a91");
        assertThat(response.timestamp()).isNotNull();
    }

    @Test
    void statusCodesFollowTheCaseStudyConventions() {
        assertThat(ErrorCode.UNAUTHENTICATED.status()).isEqualTo(401);
        assertThat(ErrorCode.FORBIDDEN.status()).isEqualTo(403);
        assertThat(ErrorCode.NOT_FOUND.status()).isEqualTo(404);
        assertThat(ErrorCode.CONFLICT.status()).isEqualTo(409);
        assertThat(ErrorCode.BUSINESS_RULE_VIOLATION.status()).isEqualTo(422);
    }

    @Test
    void rejectsMissingCode() {
        assertThatThrownBy(() -> new ErrorResponse(java.time.Instant.now(), 400, null, "x", null))
                .isInstanceOf(NullPointerException.class);
    }
}
