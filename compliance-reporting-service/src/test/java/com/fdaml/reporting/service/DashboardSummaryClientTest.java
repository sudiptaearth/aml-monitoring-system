package com.fdaml.reporting.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.fdaml.common.web.CorrelationId;
import com.fdaml.common.resilience.DownstreamCircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.cloud.client.DefaultServiceInstance;
import org.springframework.cloud.client.discovery.DiscoveryClient;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class DashboardSummaryClientTest {
    private DiscoveryClient discovery;
    private MockRestServiceServer server;
    private DashboardSummaryClient client;
    private Map<String, CircuitBreaker> breakers;

    @BeforeEach
    void setUp() {
        discovery = mock(DiscoveryClient.class);
        var builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        breakers = Map.of("alert-service", DownstreamCircuitBreaker.create("test-alert"),
                "case-management-service", DownstreamCircuitBreaker.create("test-case"),
                "transaction-service", DownstreamCircuitBreaker.create("test-transaction"));
        client = new DashboardSummaryClient(discovery, builder.build(), breakers);
        when(discovery.getInstances("case-management-service"))
                .thenReturn(List.of(new DefaultServiceInstance("c1", "case-management-service", "localhost", 8086, false)));
    }

    @Test
    void forwardsTokenAndCorrelationIdToCaseService() {
        server.expect(requestTo("http://localhost:8086/api/v1/cases/summary"))
                .andExpect(method(HttpMethod.GET))
                .andExpect(header("Authorization", "Bearer analyst-token"))
                .andExpect(header(CorrelationId.HEADER, "corr-1"))
                .andRespond(withSuccess("""
                        {"open":2,"unassigned":1,"pendingApproval":0,"closed":4,"mine":1}
                        """, MediaType.APPLICATION_JSON));
        MDC.put(CorrelationId.MDC_KEY, "corr-1");
        try {
            assertThat(client.cases("analyst-token")).hasValueSatisfying(c -> assertThat(c.mine()).isEqualTo(1));
        } finally {
            MDC.remove(CorrelationId.MDC_KEY);
        }
        server.verify();
    }

    @Test
    void rejectsIncompleteOrFailedSummariesInsteadOfFabricatingCounts() {
        server.expect(requestTo("http://localhost:8086/api/v1/cases/summary"))
                .andRespond(withSuccess("{\"open\":2}", MediaType.APPLICATION_JSON));
        assertThat(client.cases("token")).isEmpty();
        server.verify();
        server.reset();
        server.expect(requestTo("http://localhost:8086/api/v1/cases/summary"))
                .andRespond(withStatus(HttpStatus.SERVICE_UNAVAILABLE));
        assertThat(client.cases("token")).isEmpty();
        server.verify();
        when(discovery.getInstances("case-management-service")).thenReturn(List.of());
        assertThat(client.cases("token")).isEmpty();
    }

    @Test
    void readsAlertAndTransactionSummariesFromTheirOwningServices() {
        when(discovery.getInstances("alert-service"))
                .thenReturn(List.of(new DefaultServiceInstance("a1", "alert-service", "localhost", 8085, false)));
        when(discovery.getInstances("transaction-service"))
                .thenReturn(List.of(new DefaultServiceInstance("t1", "transaction-service", "localhost", 8083, false)));
        server.expect(requestTo("http://localhost:8085/api/v1/alerts/summary"))
                .andExpect(header("Authorization", "Bearer token"))
                .andRespond(withSuccess("""
                        {"total":10,"open":3,"unassigned":1,"linkedToCase":4,"closed":7,"openBySeverity":{"HIGH":2}}
                        """, MediaType.APPLICATION_JSON));
        server.expect(requestTo("http://localhost:8083/api/v1/transactions/summary"))
                .andExpect(header("Authorization", "Bearer token"))
                .andRespond(withSuccess("""
                        {"total":20,"monitored":18,"matched":2,"waiting":1,"quarantined":1}
                        """, MediaType.APPLICATION_JSON));
        assertThat(client.alerts("token")).hasValueSatisfying(a -> assertThat(a.openBySeverity()).containsEntry("HIGH", 2L));
        assertThat(client.transactions("token")).hasValueSatisfying(t -> assertThat(t.total()).isEqualTo(20L));
        server.verify();
    }

    @Test
    void opensOnlyTheFailedDependencyAndRecoversAfterProbes() {
        String uri = "http://localhost:8086/api/v1/cases/summary";
        server.expect(org.springframework.test.web.client.ExpectedCount.times(5), requestTo(uri))
                .andRespond(withStatus(HttpStatus.SERVICE_UNAVAILABLE));
        for (int i = 0; i < 6; i++) {
            assertThat(client.cases("token")).isEmpty();
        }
        server.verify();
        verify(discovery, times(5)).getInstances("case-management-service");
        CircuitBreaker cases = breakers.get("case-management-service");
        assertThat(cases.getState()).isEqualTo(CircuitBreaker.State.OPEN);
        assertThat(breakers.get("alert-service").getState()).isEqualTo(CircuitBreaker.State.CLOSED);
        assertThat(breakers.get("transaction-service").getState()).isEqualTo(CircuitBreaker.State.CLOSED);

        when(discovery.getInstances("alert-service"))
                .thenReturn(List.of(new DefaultServiceInstance("a1", "alert-service", "localhost", 8085, false)));
        server.reset();
        server.expect(requestTo("http://localhost:8085/api/v1/alerts/summary"))
                .andRespond(withSuccess("""
                        {"total":10,"open":3,"unassigned":1,"linkedToCase":4,"closed":7,"openBySeverity":{"HIGH":2}}
                        """, MediaType.APPLICATION_JSON));
        assertThat(client.alerts("token")).isPresent();
        server.verify();

        cases.transitionToHalfOpenState();
        server.reset();
        server.expect(org.springframework.test.web.client.ExpectedCount.times(2), requestTo(uri))
                .andRespond(withSuccess("""
                        {"open":2,"unassigned":1,"pendingApproval":0,"closed":4,"mine":1}
                        """, MediaType.APPLICATION_JSON));
        assertThat(client.cases("token")).isPresent();
        assertThat(client.cases("token")).isPresent();
        assertThat(cases.getState()).isEqualTo(CircuitBreaker.State.CLOSED);
        server.verify();
    }

    @Test
    void forbiddenResponsesDoNotTripTheSharedCircuit() {
        server.expect(org.springframework.test.web.client.ExpectedCount.times(6),
                        requestTo("http://localhost:8086/api/v1/cases/summary"))
                .andRespond(withStatus(HttpStatus.FORBIDDEN));
        for (int i = 0; i < 6; i++) {
            assertThat(client.cases("token")).isEmpty();
        }
        assertThat(breakers.get("case-management-service").getState()).isEqualTo(CircuitBreaker.State.CLOSED);
        server.verify();
    }
}
