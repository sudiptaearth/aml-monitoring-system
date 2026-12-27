package com.fdaml.common.resilience;

import com.fdaml.common.error.ApiException;
import com.fdaml.common.error.ErrorCode;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import java.time.Duration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class DownstreamCircuitBreaker {
    private static final Logger log = LoggerFactory.getLogger(DownstreamCircuitBreaker.class);

    private DownstreamCircuitBreaker() {
    }

    public static CircuitBreaker create(String name) {
        CircuitBreakerConfig config = CircuitBreakerConfig.custom()
                .slidingWindowSize(10)
                .minimumNumberOfCalls(5)
                .failureRateThreshold(50)
                .waitDurationInOpenState(Duration.ofSeconds(30))
                .permittedNumberOfCallsInHalfOpenState(2)
                .recordException(ex -> !(ex instanceof ClientRejection)
                        && (!(ex instanceof ApiException api) || api.errorCode() == ErrorCode.DEPENDENCY_UNAVAILABLE))
                .build();
        CircuitBreaker breaker = CircuitBreaker.of(name, config);
        breaker.getEventPublisher().onStateTransition(event ->
                log.info("Circuit breaker {} changed from {} to {}", name,
                        event.getStateTransition().getFromState(), event.getStateTransition().getToState()));
        return breaker;
    }

    public static ApiException clientRejection() {
        return new ClientRejection();
    }

    private static final class ClientRejection extends ApiException {
        private ClientRejection() {
            super(ErrorCode.DEPENDENCY_UNAVAILABLE);
        }
    }
}
