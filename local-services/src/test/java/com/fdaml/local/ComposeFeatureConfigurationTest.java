package com.fdaml.local;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.yaml.snakeyaml.Yaml;

class ComposeFeatureConfigurationTest {
    @Test
    void evidenceAndRiskSettingsReachTheServicesAndDefaultToDisabled() throws IOException {
        Map<?, ?> compose;
        try (var reader = Files.newBufferedReader(Path.of("..", "docker-compose.yml"))) {
            compose = (Map<?, ?>) new Yaml().load(reader);
        }
        Map<?, ?> services = (Map<?, ?>) compose.get("services");
        for (String name : new String[] {"business-services", "case-management-service"}) {
            Map<?, ?> env = environment(services, name);
            assertThat(env.get("FDAML_EVIDENCE_STORAGE_ENABLED"))
                    .isEqualTo("${FDAML_EVIDENCE_STORAGE_ENABLED:-false}");
            for (String key : new String[] {"ENDPOINT", "BUCKET", "ACCESS_KEY", "SECRET_KEY"}) {
                assertThat(env.containsKey("FDAML_EVIDENCE_STORAGE_" + key)).isTrue();
            }
        }
        for (String name : new String[] {"business-services", "monitoring-service"}) {
            Map<?, ?> env = environment(services, name);
            assertThat(env.get("FDAML_MONITORING_RISK_ENABLED"))
                    .isEqualTo("${FDAML_MONITORING_RISK_ENABLED:-false}");
            assertThat(env.get("FDAML_MONITORING_RISK_KEY")).isEqualTo("${FDAML_MONITORING_RISK_KEY:-}");
            assertThat(env.containsKey("FDAML_MONITORING_RISK_URL")).isTrue();
        }
        assertThat(environment(services, "customer-risk-service").get("FDAML_MONITORING_RISK_KEY"))
                .isEqualTo("${FDAML_MONITORING_RISK_KEY:-}");
    }

    private static Map<?, ?> environment(Map<?, ?> services, String name) {
        Map<?, ?> service = (Map<?, ?>) services.get(name);
        return (Map<?, ?>) service.get("environment");
    }
}
