package com.fdaml.reporting.service;

import com.fdaml.common.error.ApiException;
import com.fdaml.common.error.ErrorCode;
import com.fdaml.common.resilience.DownstreamCircuitBreaker;
import com.fdaml.common.web.CorrelationId;
import com.fdaml.reporting.dto.DashboardCounts;
import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import java.net.URI;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Predicate;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cloud.client.ServiceInstance;
import org.springframework.cloud.client.discovery.DiscoveryClient;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.util.UriComponentsBuilder;

@Service
public class DashboardSummaryClient {
    private static final Logger log = LoggerFactory.getLogger(DashboardSummaryClient.class);
    private final DiscoveryClient discovery;
    private final RestClient client;
    private final Map<String, CircuitBreaker> breakers;

    @Autowired
    public DashboardSummaryClient(DiscoveryClient discovery) {
        this(discovery, createClient(), Map.of(
                "alert-service", DownstreamCircuitBreaker.create("dashboard-to-alert"),
                "case-management-service", DownstreamCircuitBreaker.create("dashboard-to-case"),
                "transaction-service", DownstreamCircuitBreaker.create("dashboard-to-transaction")));
    }

    DashboardSummaryClient(DiscoveryClient discovery, RestClient client, Map<String, CircuitBreaker> breakers) {
        this.discovery = discovery;
        this.client = client;
        this.breakers = breakers;
    }

    private static RestClient createClient() {
        var http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3))
                .followRedirects(HttpClient.Redirect.NEVER).build();
        var requests = new JdkClientHttpRequestFactory(http);
        requests.setReadTimeout(Duration.ofSeconds(5));
        return RestClient.builder().requestFactory(requests).build();
    }

    public Optional<DashboardCounts.Alerts> alerts(String token) {
        return get("alert-service", "/api/v1/alerts/summary", token, DashboardCounts.Alerts.class,
                DashboardCounts.Alerts::valid);
    }

    public Optional<DashboardCounts.Cases> cases(String token) {
        return get("case-management-service", "/api/v1/cases/summary", token, DashboardCounts.Cases.class,
                DashboardCounts.Cases::valid);
    }

    public Optional<DashboardCounts.Transactions> transactions(String token) {
        return get("transaction-service", "/api/v1/transactions/summary", token, DashboardCounts.Transactions.class,
                DashboardCounts.Transactions::valid);
    }

    private <T> Optional<T> get(String service, String path, String token, Class<T> type, Predicate<T> valid) {
        try {
            return breakers.get(service).executeSupplier(() -> fetch(service, path, token, type, valid));
        } catch (CallNotPermittedException ex) {
            return Optional.empty();
        } catch (ApiException ex) {
            if (ex.errorCode() != ErrorCode.DEPENDENCY_UNAVAILABLE) {
                throw ex;
            }
            return Optional.empty();
        }
    }

    private <T> Optional<T> fetch(String service, String path, String token, Class<T> type, Predicate<T> valid) {
        List<ServiceInstance> instances = discovery.getInstances(service);
        if (instances.isEmpty()) {
            log.warn("Dashboard dependency {} is not registered", service);
            throw new ApiException(ErrorCode.DEPENDENCY_UNAVAILABLE);
        }
        URI uri = UriComponentsBuilder.fromUri(instances.getFirst().getUri()).path(path).build().toUri();
        try {
            T result = client.get().uri(uri).headers(headers -> {
                headers.setBearerAuth(token);
                String correlationId = MDC.get(CorrelationId.MDC_KEY);
                if (correlationId != null) {
                    headers.set(CorrelationId.HEADER, correlationId);
                }
            }).retrieve().body(type);
            if (result == null || !valid.test(result)) {
                log.warn("Dashboard dependency {} returned an invalid summary", service);
                throw new ApiException(ErrorCode.DEPENDENCY_UNAVAILABLE);
            }
            return Optional.of(result);
        } catch (RestClientResponseException ex) {
            int status = ex.getStatusCode().value();
            log.warn("Dashboard dependency {} returned HTTP {}", service, status);
            if (status >= 400 && status < 500) {
                return Optional.empty();
            }
            throw new ApiException(ErrorCode.DEPENDENCY_UNAVAILABLE);
        } catch (RestClientException ex) {
            log.warn("Dashboard dependency {} request failed: {}", service, ex.getClass().getSimpleName());
            throw new ApiException(ErrorCode.DEPENDENCY_UNAVAILABLE);
        }
    }
}
