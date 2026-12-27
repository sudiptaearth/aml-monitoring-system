package com.fdaml.reporting.service;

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
import org.springframework.cloud.client.ServiceInstance;
import org.springframework.cloud.client.discovery.DiscoveryClient;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.util.UriComponentsBuilder;

@Service
public class CaseReferenceClient {
    private static final Logger log = LoggerFactory.getLogger(CaseReferenceClient.class);
    private final DiscoveryClient discovery;
    private final RestClient client;
    private final CircuitBreaker breaker = DownstreamCircuitBreaker.create("report-to-case");

    public CaseReferenceClient(DiscoveryClient discovery) {
        this.discovery = discovery;
        var http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3))
                .followRedirects(HttpClient.Redirect.NEVER).build();
        var requests = new JdkClientHttpRequestFactory(http);
        requests.setReadTimeout(Duration.ofSeconds(5));
        this.client = RestClient.builder().requestFactory(requests).build();
    }

    public void requireClosed(String caseId, String token) {
        try {
            breaker.executeRunnable(() -> check(caseId, token));
        } catch (CallNotPermittedException ex) {
            throw new ApiException(ErrorCode.DEPENDENCY_UNAVAILABLE);
        }
    }

    private void check(String caseId, String token) {
        List<ServiceInstance> instances = discovery.getInstances("case-management-service");
        if (instances.isEmpty()) {
            throw new ApiException(ErrorCode.DEPENDENCY_UNAVAILABLE);
        }
        URI uri = UriComponentsBuilder.fromUri(instances.getFirst().getUri())
                .path("/api/v1/cases/{caseId}").encode().buildAndExpand(caseId).toUri();
        try {
            CaseDetail response = client.get().uri(uri).headers(headers -> {
                headers.setBearerAuth(token);
                String correlationId = MDC.get(CorrelationId.MDC_KEY);
                if (correlationId != null) {
                    headers.set(CorrelationId.HEADER, correlationId);
                }
            }).retrieve().body(CaseDetail.class);
            if (response == null || response.summary() == null
                    || !caseId.equals(response.summary().caseId()) || response.summary().status() == null) {
                throw new ApiException(ErrorCode.DEPENDENCY_UNAVAILABLE);
            }
            if (!"CLOSED_REVIEWED".equals(response.summary().status())) {
                throw new ApiException(ErrorCode.CONFLICT, "The linked case must be closed");
            }
        } catch (RestClientResponseException ex) {
            int status = ex.getStatusCode().value();
            if (status == 404) throw new ApiException(ErrorCode.NOT_FOUND);
            if (status == 401) throw new ApiException(ErrorCode.UNAUTHENTICATED);
            if (status == 403) throw new ApiException(ErrorCode.FORBIDDEN);
            log.warn("Case service returned HTTP {}", status);
            if (status >= 400 && status < 500) throw DownstreamCircuitBreaker.clientRejection();
            throw new ApiException(ErrorCode.DEPENDENCY_UNAVAILABLE);
        } catch (RestClientException ex) {
            log.warn("Case service request failed: {}", ex.getClass().getSimpleName());
            throw new ApiException(ErrorCode.DEPENDENCY_UNAVAILABLE);
        }
    }

    record CaseDetail(CaseSummary summary) {
    }

    record CaseSummary(String caseId, String status) {
    }
}
