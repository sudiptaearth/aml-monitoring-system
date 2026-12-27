package com.fdaml.transaction.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.client.ExpectedCount.once;
import static org.springframework.test.web.client.ExpectedCount.times;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.fdaml.common.error.ApiException;
import com.fdaml.common.error.ErrorCode;
import com.fdaml.common.resilience.DownstreamCircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.cloud.client.DefaultServiceInstance;
import org.springframework.cloud.client.discovery.DiscoveryClient;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class MonitoringResultClientTest {

    private DiscoveryClient discovery;
    private MockRestServiceServer server;
    private MonitoringResultClient client;
    private CircuitBreaker breaker;

    @BeforeEach
    void setUp() {
        discovery = mock(DiscoveryClient.class);
        var builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        breaker = DownstreamCircuitBreaker.create("test-monitoring");
        client = new MonitoringResultClient(discovery, builder.build(), breaker);
        when(discovery.getInstances("monitoring-service"))
                .thenReturn(List.of(new DefaultServiceInstance("m1", "monitoring-service", "localhost", 8084, false)));
    }

    @Test
    void forwardsTheBearerTokenAndReturnsMonitoringDetails() {
        server.expect(once(), requestTo("http://localhost:8084/api/v1/monitoring-results/transactions/TXN-1"))
                .andExpect(method(HttpMethod.GET))
                .andExpect(header("Authorization", "Bearer token"))
                .andRespond(withSuccess("""
                        {"transactionId":"TXN-1","customerId":"CUS-1","outcome":"NO_MATCH",
                         "rulesEvaluated":"TM-001 v1","warnings":null,"evaluatedAt":"2026-12-01T10:00:00Z",
                         "matches":[]}
                        """, MediaType.APPLICATION_JSON));
        var result = client.get("TXN-1", "token");
        assertThat(result.transactionId()).isEqualTo("TXN-1");
        assertThat(result.matches()).isEmpty();
        server.verify();
    }

    @Test
    void distinguishesMissingResultsFromServiceFailures() {
        server.expect(requestTo("http://localhost:8084/api/v1/monitoring-results/transactions/TXN-1"))
                .andRespond(withStatus(HttpStatus.NOT_FOUND));
        assertThatThrownBy(() -> client.get("TXN-1", "token"))
                .isInstanceOfSatisfying(ApiException.class, e -> assertThat(e.errorCode()).isEqualTo(ErrorCode.NOT_FOUND));

        server.reset();
        server.expect(requestTo("http://localhost:8084/api/v1/monitoring-results/transactions/TXN-1"))
                .andRespond(withStatus(HttpStatus.SERVICE_UNAVAILABLE));
        assertThatThrownBy(() -> client.get("TXN-1", "token"))
                .isInstanceOfSatisfying(ApiException.class,
                        e -> assertThat(e.errorCode()).isEqualTo(ErrorCode.DEPENDENCY_UNAVAILABLE));

        when(discovery.getInstances("monitoring-service")).thenReturn(List.of());
        assertThatThrownBy(() -> client.get("TXN-1", "token"))
                .isInstanceOfSatisfying(ApiException.class,
                        e -> assertThat(e.errorCode()).isEqualTo(ErrorCode.DEPENDENCY_UNAVAILABLE));
    }

    @Test
    void opensAfterFailuresAndRecoversAfterSuccessfulProbes() {
        String uri = "http://localhost:8084/api/v1/monitoring-results/transactions/TXN-1";
        server.expect(times(5), requestTo(uri)).andRespond(withStatus(HttpStatus.SERVICE_UNAVAILABLE));
        for (int i = 0; i < 5; i++) {
            assertThatThrownBy(() -> client.get("TXN-1", "token"))
                    .isInstanceOfSatisfying(ApiException.class,
                            e -> assertThat(e.errorCode()).isEqualTo(ErrorCode.DEPENDENCY_UNAVAILABLE));
        }
        assertThat(breaker.getState()).isEqualTo(CircuitBreaker.State.OPEN);
        assertThatThrownBy(() -> client.get("TXN-1", "token"))
                .isInstanceOfSatisfying(ApiException.class,
                        e -> assertThat(e.errorCode()).isEqualTo(ErrorCode.DEPENDENCY_UNAVAILABLE));
        server.verify();

        breaker.transitionToHalfOpenState();
        server.reset();
        server.expect(times(2), requestTo(uri)).andRespond(withSuccess("""
                {"transactionId":"TXN-1","customerId":"CUS-1","outcome":"NO_MATCH",
                 "rulesEvaluated":"TM-001 v1","warnings":null,"evaluatedAt":"2026-12-01T10:00:00Z","matches":[]}
                """, MediaType.APPLICATION_JSON));
        client.get("TXN-1", "token");
        client.get("TXN-1", "token");
        assertThat(breaker.getState()).isEqualTo(CircuitBreaker.State.CLOSED);
        server.verify();
    }

    @Test
    void opensAtFiftyPercentAfterTheMinimumNumberOfCalls() {
        String uri = "http://localhost:8084/api/v1/monitoring-results/transactions/TXN-1";
        String result = """
                {"transactionId":"TXN-1","customerId":"CUS-1","outcome":"NO_MATCH",
                 "rulesEvaluated":"TM-001 v1","warnings":null,"evaluatedAt":"2026-12-01T10:00:00Z","matches":[]}
                """;
        server.expect(requestTo(uri)).andRespond(withStatus(HttpStatus.SERVICE_UNAVAILABLE));
        server.expect(requestTo(uri)).andRespond(withSuccess(result, MediaType.APPLICATION_JSON));
        server.expect(requestTo(uri)).andRespond(withStatus(HttpStatus.SERVICE_UNAVAILABLE));
        server.expect(requestTo(uri)).andRespond(withSuccess(result, MediaType.APPLICATION_JSON));
        server.expect(requestTo(uri)).andRespond(withSuccess(result, MediaType.APPLICATION_JSON));
        server.expect(requestTo(uri)).andRespond(withStatus(HttpStatus.SERVICE_UNAVAILABLE));

        assertThatThrownBy(() -> client.get("TXN-1", "token")).isInstanceOf(ApiException.class);
        client.get("TXN-1", "token");
        assertThatThrownBy(() -> client.get("TXN-1", "token")).isInstanceOf(ApiException.class);
        client.get("TXN-1", "token");
        client.get("TXN-1", "token");
        assertThat(breaker.getState()).isEqualTo(CircuitBreaker.State.CLOSED);
        assertThatThrownBy(() -> client.get("TXN-1", "token")).isInstanceOf(ApiException.class);
        assertThat(breaker.getState()).isEqualTo(CircuitBreaker.State.OPEN);
        server.verify();
    }

    @Test
    void missingResultsAndAuthorizationFailuresDoNotOpenTheCircuit() {
        String uri = "http://localhost:8084/api/v1/monitoring-results/transactions/TXN-1";
        server.expect(times(6), requestTo(uri)).andRespond(withStatus(HttpStatus.NOT_FOUND));
        server.expect(times(6), requestTo(uri)).andRespond(withStatus(HttpStatus.FORBIDDEN));
        server.expect(times(6), requestTo(uri)).andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS));
        for (int i = 0; i < 6; i++) {
            assertThatThrownBy(() -> client.get("TXN-1", "token"))
                    .isInstanceOfSatisfying(ApiException.class, e -> assertThat(e.errorCode()).isEqualTo(ErrorCode.NOT_FOUND));
        }
        for (int i = 0; i < 6; i++) {
            assertThatThrownBy(() -> client.get("TXN-1", "token"))
                    .isInstanceOfSatisfying(ApiException.class, e -> assertThat(e.errorCode()).isEqualTo(ErrorCode.FORBIDDEN));
        }
        for (int i = 0; i < 6; i++) {
            assertThatThrownBy(() -> client.get("TXN-1", "token"))
                    .isInstanceOfSatisfying(ApiException.class,
                            e -> assertThat(e.errorCode()).isEqualTo(ErrorCode.DEPENDENCY_UNAVAILABLE));
        }
        assertThat(breaker.getState()).isEqualTo(CircuitBreaker.State.CLOSED);
        server.verify();
    }
}
