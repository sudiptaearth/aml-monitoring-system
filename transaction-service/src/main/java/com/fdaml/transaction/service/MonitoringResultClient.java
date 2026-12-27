package com.fdaml.transaction.service;

import com.fdaml.common.dto.MonitoringResultDto;
import com.fdaml.common.error.ApiException;
import com.fdaml.common.error.ErrorCode;
import com.fdaml.common.resilience.DownstreamCircuitBreaker;
import com.fdaml.common.web.CorrelationId;
import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import java.net.URI;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.List;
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
public class MonitoringResultClient {

    private static final Logger log = LoggerFactory.getLogger(MonitoringResultClient.class);
    private final DiscoveryClient discovery;
    private final RestClient client;
    private final CircuitBreaker breaker;

    @Autowired
    public MonitoringResultClient(DiscoveryClient discovery) {
        this(discovery, createClient(), DownstreamCircuitBreaker.create("transaction-to-monitoring"));
    }

    MonitoringResultClient(DiscoveryClient discovery, RestClient client, CircuitBreaker breaker) {
        this.discovery = discovery;
        this.client = client;
        this.breaker = breaker;
    }

    private static RestClient createClient() {
        var http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3))
                .followRedirects(HttpClient.Redirect.NEVER).build();
        var requests = new JdkClientHttpRequestFactory(http);
        requests.setReadTimeout(Duration.ofSeconds(5));
        return RestClient.builder().requestFactory(requests).build();
    }

    public MonitoringResultDto get(String transactionId, String token) {
        try {
            return breaker.executeSupplier(() -> fetch(transactionId, token));
        } catch (CallNotPermittedException ex) {
            throw new ApiException(ErrorCode.DEPENDENCY_UNAVAILABLE);
        }
    }

    private MonitoringResultDto fetch(String transactionId, String token) {
        List<ServiceInstance> instances = discovery.getInstances("monitoring-service");
        if (instances.isEmpty()) {
            throw new ApiException(ErrorCode.DEPENDENCY_UNAVAILABLE);
        }
        URI uri = UriComponentsBuilder.fromUri(instances.getFirst().getUri())
                .path("/api/v1/monitoring-results/transactions/{transactionId}")
                .encode().buildAndExpand(transactionId).toUri();
        try {
            MonitoringResultDto result = client.get().uri(uri)
                    .headers(headers -> {
                        headers.setBearerAuth(token);
                        String correlationId = MDC.get(CorrelationId.MDC_KEY);
                        if (correlationId != null) {
                            headers.set(CorrelationId.HEADER, correlationId);
                        }
                    })
                    .retrieve().body(MonitoringResultDto.class);
            if (result == null || !transactionId.equals(result.transactionId())
                    || result.outcome() == null || result.matches() == null) {
                log.warn("Monitoring service returned an invalid result");
                throw new ApiException(ErrorCode.DEPENDENCY_UNAVAILABLE);
            }
            return result;
        } catch (RestClientResponseException ex) {
            if (ex.getStatusCode().value() == 404) {
                throw new ApiException(ErrorCode.NOT_FOUND, "No monitoring result is available");
            }
            if (ex.getStatusCode().value() == 401) {
                throw new ApiException(ErrorCode.UNAUTHENTICATED);
            }
            if (ex.getStatusCode().value() == 403) {
                throw new ApiException(ErrorCode.FORBIDDEN);
            }
            log.warn("Monitoring service returned HTTP {}", ex.getStatusCode().value());
            if (ex.getStatusCode().is4xxClientError()) {
                throw DownstreamCircuitBreaker.clientRejection();
            }
            throw new ApiException(ErrorCode.DEPENDENCY_UNAVAILABLE);
        } catch (RestClientException ex) {
            log.warn("Monitoring service request failed", ex);
            throw new ApiException(ErrorCode.DEPENDENCY_UNAVAILABLE);
        }
    }
}
