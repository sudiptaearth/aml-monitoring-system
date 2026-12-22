package com.fdaml.gateway;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.boot.webtestclient.autoconfigure.AutoConfigureWebTestClient;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.reactive.server.WebTestClient;

/** The gateway serving the portal itself, as it does when the system runs without Docker. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = "eureka.client.enabled=false")
@AutoConfigureWebTestClient
class PortalTests {

    @TempDir
    static Path portal;

    @LocalServerPort
    private int port;

    @Autowired
    private WebTestClient client;

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("fdaml.portal.directory", portal::toString);
    }

    @BeforeAll
    static void files() throws IOException {
        Files.writeString(portal.resolve("index.html"), "<p>portal</p>");
        Files.createDirectory(portal.resolve("assets"));
        Files.writeString(portal.resolve("assets/index-BwdBkkUD.css"), "p{}");
        Files.writeString(portal.resolveSibling("secret.txt"), "secret");
    }

    @Test
    void opensEveryPortalAddressWithTheSameProtectionAsNginx() {
        for (String address : new String[] {"/", "/alerts/AL-10001"}) {
            client.get().uri(address).exchange().expectStatus().isOk()
                    .expectHeader().valueEquals("Cache-Control", "no-store")
                    .expectHeader().valueEquals("X-Frame-Options", "DENY")
                    .expectHeader().exists("Content-Security-Policy")
                    .expectBody(String.class).isEqualTo("<p>portal</p>");
        }
    }

    @Test
    void cachesHashedFilesAndReportsMissingOnes() {
        client.get().uri("/assets/index-BwdBkkUD.css").exchange().expectStatus().isOk()
                .expectHeader().valueMatches("Cache-Control", ".*immutable.*");
        client.get().uri("/assets/gone.js").exchange().expectStatus().isNotFound();
    }

    @Test
    void opensNothingElse() {
        client.get().uri("/api/v1/alerts").exchange().expectStatus().isUnauthorized();
        client.get().uri("/actuator/gateway/routes").exchange().expectStatus().isUnauthorized();
        for (String address : new String[] {"/../secret.txt", "/..%2Fsecret.txt", "/assets/..%5C..%5Csecret.txt"}) {
            byte[] body = client.get().uri(URI.create("http://127.0.0.1:" + port + address)).exchange().expectBody().returnResult().getResponseBody();
            assertThat(body == null ? "" : new String(body, StandardCharsets.UTF_8)).isNotEqualTo("secret");
        }
    }
}
