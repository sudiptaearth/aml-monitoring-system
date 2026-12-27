package com.fdaml.reporting.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.fdaml.common.error.ApiException;
import com.fdaml.common.error.ErrorCode;
import com.fdaml.common.web.CorrelationId;
import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.cloud.client.DefaultServiceInstance;
import org.springframework.cloud.client.discovery.DiscoveryClient;

class CaseReferenceClientTest {
    private HttpServer server;
    private CaseReferenceClient client;
    private final AtomicReference<String> body = new AtomicReference<>();
    private final AtomicReference<Integer> status = new AtomicReference<>();
    private final AtomicReference<String> authorization = new AtomicReference<>();
    private final AtomicReference<String> correlation = new AtomicReference<>();

    @BeforeEach
    void start() throws Exception {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/api/v1/cases/CASE-1", exchange -> {
            authorization.set(exchange.getRequestHeaders().getFirst("Authorization"));
            correlation.set(exchange.getRequestHeaders().getFirst(CorrelationId.HEADER));
            byte[] response = body.get().getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(status.get(), response.length);
            try (var output = exchange.getResponseBody()) {
                output.write(response);
            }
        });
        server.start();
        DiscoveryClient discovery = mock(DiscoveryClient.class);
        when(discovery.getInstances("case-management-service")).thenReturn(List.of(
                new DefaultServiceInstance("case-1", "case-management-service", "127.0.0.1",
                        server.getAddress().getPort(), false)));
        client = new CaseReferenceClient(discovery);
    }

    @AfterEach
    void stop() {
        MDC.remove(CorrelationId.MDC_KEY);
        server.stop(0);
    }

    @Test
    void forwardsCallerAndAcceptsOnlyTheMatchingClosedCase() {
        status.set(200);
        body.set("{\"summary\":{\"caseId\":\"CASE-1\",\"status\":\"CLOSED_REVIEWED\"}}");
        MDC.put(CorrelationId.MDC_KEY, "corr-report");
        client.requireClosed("CASE-1", "caller-token");
        assertThat(authorization.get()).isEqualTo("Bearer caller-token");
        assertThat(correlation.get()).isEqualTo("corr-report");
    }

    @Test
    void rejectsOpenMissingAndInvalidCases() {
        status.set(200);
        body.set("{\"summary\":{\"caseId\":\"CASE-1\",\"status\":\"UNDER_INVESTIGATION\"}}");
        assertError(ErrorCode.CONFLICT);
        body.set("{\"summary\":{\"caseId\":\"CASE-OTHER\",\"status\":\"CLOSED_REVIEWED\"}}");
        assertError(ErrorCode.DEPENDENCY_UNAVAILABLE);
        status.set(404);
        body.set("{}");
        assertError(ErrorCode.NOT_FOUND);
    }

    private void assertError(ErrorCode code) {
        assertThatThrownBy(() -> client.requireClosed("CASE-1", "caller-token"))
                .isInstanceOfSatisfying(ApiException.class, error -> assertThat(error.errorCode()).isEqualTo(code));
    }
}
