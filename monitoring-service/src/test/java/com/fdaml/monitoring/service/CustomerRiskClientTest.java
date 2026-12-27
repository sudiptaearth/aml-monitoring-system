package com.fdaml.monitoring.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class CustomerRiskClientTest {
    private static final String KEY = "0123456789abcdef0123456789abcdef";
    private HttpServer server;
    private String base;
    private volatile int status = 200;
    private volatile String receivedKey;
    private volatile String body = """
            {"customerId":"CUS-1","riskScore":71,"riskBand":"HIGH",
             "methodologyVersion":"v1","assessedAt":"2026-12-01T00:00:00Z"}
            """;

    @BeforeEach
    void start() throws Exception {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            receivedKey = exchange.getRequestHeaders().getFirst("X-Monitoring-Risk-Key");
            byte[] response = body.getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(status, response.length);
            try (var out = exchange.getResponseBody()) { out.write(response); }
        });
        server.start();
        base = "http://127.0.0.1:" + server.getAddress().getPort();
    }

    @AfterEach
    void stop() { server.stop(0); }

    @Test
    void acceptsValidSnapshotAndRejectsMissingProfileAndInvalidSnapshot() {
        CustomerRiskClient client = new CustomerRiskClient(true, base, KEY);
        assertThat(client.current("CUS-1").riskScore()).isEqualTo(71);
        assertThat(receivedKey).isEqualTo(KEY);
        status = 404;
        assertThatThrownBy(() -> client.current("CUS-1")).isInstanceOf(IllegalStateException.class);
        status = 200;
        body = body.replace("\"HIGH\"", "\"LOW\"");
        assertThatThrownBy(() -> client.current("CUS-1")).isInstanceOf(IllegalStateException.class);
        body = """
                {"customerId":"CUS-1","riskBand":"LOW","methodologyVersion":"v1",
                 "assessedAt":"2026-12-01T00:00:00Z"}
                """;
        assertThatThrownBy(() -> client.current("CUS-1")).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void refusesMissingCredentialOrInsecureRemoteTransport() {
        assertThatThrownBy(() -> new CustomerRiskClient(true, base, "").current("CUS-1"))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> new CustomerRiskClient(true, "http://example.test", KEY).current("CUS-1"))
                .isInstanceOf(IllegalStateException.class);
    }
}
