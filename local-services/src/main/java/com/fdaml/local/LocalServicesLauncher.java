package com.fdaml.local;

import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import java.util.TreeSet;
import java.util.jar.JarFile;

/**
 * Starts several services in one JVM, so a laptop loads Spring, Hibernate and Kafka once instead of once per service.
 *
 * <p>The libraries are on the launcher's own class path and shared. Each service's jar gets its own class loader, so
 * its classes, application.yml and database migrations stay separate. Each service keeps its own port, database and
 * Eureka entry. Real environments run one container per service; nothing in the services depends on this class.
 */
public final class LocalServicesLauncher {

    private LocalServicesLauncher() {
    }

    /** Takes the folder that holds one jar per service, named after the service. */
    public static void main(String[] args) throws Exception {
        Path folder = Path.of(args.length > 0 ? args[0] : "/app/services");
        Properties settings = loadSettings();
        // One at a time: seven parallel starts would compete for the same few cores.
        for (String service : serviceNames(settings)) {
            try {
                start(service, folder.resolve(service + ".jar"), arguments(service, settings));
            } catch (Exception | LinkageError e) {
                System.err.println("Could not start " + service + ", stopping all services");
                e.printStackTrace();
                // The container restarts as a whole, rather than running with a service missing.
                System.exit(1);
            }
        }
        System.out.println("All local services started");
    }

    private static void start(String service, Path jar, String[] args) throws Exception {
        if (!Files.isRegularFile(jar)) {
            throw new IOException("Missing " + jar);
        }
        String mainClass;
        try (JarFile file = new JarFile(jar.toFile())) {
            mainClass = file.getManifest().getMainAttributes().getValue("Main-Class");
        }
        // Stays open for as long as the service runs.
        ClassLoader loader = new URLClassLoader(service, new URL[] {jar.toUri().toURL()},
                LocalServicesLauncher.class.getClassLoader());
        Thread thread = Thread.currentThread();
        ClassLoader previous = thread.getContextClassLoader();
        String previousName = thread.getName();
        // Spring Boot finds classes and resources through the context class loader; threads it starts inherit it.
        thread.setContextClassLoader(loader);
        thread.setName(service);
        try {
            Class.forName(mainClass, true, loader).getMethod("main", String[].class).invoke(null, (Object) args);
        } finally {
            thread.setContextClassLoader(previous);
            thread.setName(previousName);
        }
    }

    static Properties loadSettings() throws IOException {
        Properties settings = new Properties();
        try (InputStream in = LocalServicesLauncher.class.getResourceAsStream("/local-services.properties")) {
            settings.load(in);
        }
        return settings;
    }

    /** The part of each key before the first dot. */
    static List<String> serviceNames(Properties settings) {
        TreeSet<String> names = new TreeSet<>();
        for (String key : settings.stringPropertyNames()) {
            names.add(key.substring(0, key.indexOf('.')));
        }
        return List.copyOf(names);
    }

    /** Command-line arguments, because environment variables are shared by every service in the JVM. */
    static String[] arguments(String service, Properties settings) {
        List<String> args = new ArrayList<>();
        for (String key : new TreeSet<>(settings.stringPropertyNames())) {
            if (key.startsWith(service + ".")) {
                args.add("--" + key.substring(service.length() + 1) + "=" + settings.getProperty(key));
            }
        }
        return args.toArray(String[]::new);
    }
}
