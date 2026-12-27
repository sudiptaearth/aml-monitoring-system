package com.fdaml.monitoring.service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Set;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.util.UriUtils;
import tools.jackson.databind.json.JsonMapper;

/** Fetches the current risk snapshot without forwarding a user token through the event stream. */
@Component
public class CustomerRiskClient {
    private static final JsonMapper JSON = JsonMapper.builder().findAndAddModules().build();
    private static final Set<String> BANDS = Set.of("LOW", "MEDIUM", "HIGH", "VERY_HIGH");
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build();
    private final boolean enabled;
    private final URI endpoint;
    private final String key;

    public CustomerRiskClient(@Value("${fdaml.monitoring.customer-risk.enabled:false}") boolean enabled,
                              @Value("${fdaml.monitoring.customer-risk.url:http://127.0.0.1:8082}") String url,
                              @Value("${fdaml.monitoring.customer-risk.key:}") String key) {
        this.enabled = enabled;
        this.endpoint = URI.create(url);
        this.key = key;
    }

    public boolean enabled() {
        return enabled;
    }

    public Snapshot current(String customerId) {
        if (key.length() < 32) {
            throw new IllegalStateException("Monitoring risk credential is not configured");
        }
        String scheme = endpoint.getScheme();
        String host = endpoint.getHost();
        if (!"https".equalsIgnoreCase(scheme) && !("http".equalsIgnoreCase(scheme)
                && ("127.0.0.1".equals(host) || "localhost".equalsIgnoreCase(host)))) {
            throw new IllegalStateException("Risk endpoint must use HTTPS except on loopback");
        }
        URI uri = URI.create(endpoint.toString().replaceAll("/+$", "")
                + "/api/v1/internal/monitoring/customer-risk/"
                + UriUtils.encodePathSegment(customerId, StandardCharsets.UTF_8));
        HttpRequest request = HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(5))
                .header("Accept", "application/json").header("X-Monitoring-Risk-Key", key).GET().build();
        try {
            HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) {
                throw new IllegalStateException("Customer risk lookup failed with HTTP " + response.statusCode());
            }
            Snapshot risk = JSON.readValue(response.body(), Snapshot.class);
            if (risk == null || !customerId.equals(risk.customerId()) || risk.riskBand() == null
                    || !BANDS.contains(risk.riskBand()) || risk.riskScore() == null
                    || risk.riskScore() < 0 || risk.riskScore() > 100
                    || !bandFor(risk.riskScore()).equals(risk.riskBand())
                    || risk.methodologyVersion() == null || risk.methodologyVersion().isBlank()
                    || risk.assessedAt() == null) {
                throw new IllegalStateException("Customer risk lookup returned an invalid snapshot");
            }
            return risk;
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Customer risk lookup interrupted", ex);
        } catch (java.io.IOException ex) {
            throw new IllegalStateException("Customer risk lookup unavailable", ex);
        }
    }

    private static String bandFor(int score) {
        if (score >= 80) return "VERY_HIGH";
        if (score >= 60) return "HIGH";
        return score >= 30 ? "MEDIUM" : "LOW";
    }

    public record Snapshot(String customerId, Integer riskScore, String riskBand, String methodologyVersion,
                           Instant assessedAt) {
    }
}
