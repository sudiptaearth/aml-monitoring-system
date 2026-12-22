package com.fdaml.local;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.HashSet;
import java.util.Properties;
import java.util.Set;
import org.junit.jupiter.api.Test;

class LocalServicesLauncherTest {

    @Test
    void everyServiceHasItsOwnPortAndDatabase() throws Exception {
        Properties settings = LocalServicesLauncher.loadSettings();
        Set<String> ports = new HashSet<>();
        Set<String> databases = new HashSet<>();

        var names = LocalServicesLauncher.serviceNames(settings);
        for (String name : names) {
            ports.add(settings.getProperty(name + ".server.port"));
            databases.add(settings.getProperty(name + ".spring.datasource.url"));
        }

        assertThat(names).hasSize(7);
        assertThat(ports).hasSize(7).doesNotContainNull();
        assertThat(databases).hasSize(7).doesNotContainNull();
    }

    @Test
    void passesOnlyTheServicesOwnSettings() {
        Properties settings = new Properties();
        settings.setProperty("alert-service.server.port", "8085");
        settings.setProperty("audit-service.server.port", "8088");

        assertThat(LocalServicesLauncher.arguments("alert-service", settings)).containsExactly("--server.port=8085");
    }
}
