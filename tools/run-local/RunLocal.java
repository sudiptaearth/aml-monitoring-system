import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.Proxy;
import java.net.Socket;
import java.net.URI;
import java.net.URLConnection;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileSystemException;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.nio.file.attribute.FileTime;
import java.security.DigestInputStream;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import javax.net.ssl.SSLException;

/**
 * Builds and runs FD-AML without Docker, on Windows, macOS and Linux, with the same parts as the Docker setup: MySQL 8,
 * Kafka, Eureka, the gateway and the services. It uses the programs that are already installed and downloads only what
 * is missing. MySQL and Kafka run as separate copies with their own data and ports, so an existing server and its data
 * are never touched.
 *
 * <p>Started by run-local.cmd and run-local.sh from the repository folder. Java runs this file without compiling it first.
 */
public class RunLocal {

    static final String USAGE = """
            Runs FD-AML without Docker. Usage: %s [command]
              check      show which programs were found and what would be downloaded
              start      build if something changed, start everything and wait until it is ready (default)
              demo-data  send the made-up demo transactions (needs Python 3.9 or newer)
              status     show whether each service answers
              logs       show the end of one log: logs services (or mysql, kafka, discovery, gateway)
              stop       stop everything (your data is kept)
              reset      stop everything and delete the data
              build      build again, even if nothing changed
            """;

    static final boolean WINDOWS = System.getProperty("os.name").startsWith("Windows");
    /** How the person started this, for the commands in messages. Git Bash does not understand ".\\". */
    static final String SCRIPT = System.getenv("RUN_LOCAL_SCRIPT") != null ? System.getenv("RUN_LOCAL_SCRIPT")
            : WINDOWS ? ".\\run-local.cmd" : "./run-local.sh";

    static final Path ROOT = Path.of("").toAbsolutePath();
    static final Path HOME = ROOT.resolve(".run-local");
    static final Path APP = HOME.resolve("app");
    static final Path DATA = HOME.resolve("data");
    static final Path LOGS = HOME.resolve("logs");
    static final Path TOOLS = HOME.resolve("tools");
    /** One file per program that was started, with its process ID. */
    static final Path PROCESSES = HOME.resolve("processes");
    static final Path BUILT = APP.resolve("built");
    static final Path FRONTEND = ROOT.resolve("frontend-react");

    static final int PORTAL_PORT = 3000;
    static final int DISCOVERY_PORT = 8761;
    /** Not the usual 3306 and 9092, so that these run next to a MySQL or Kafka of your own. */
    static final int MYSQL_PORT = 3307;
    static final int KAFKA_PORT = 9094;
    static final int KAFKA_CONTROLLER_PORT = 9095;
    static final String MYSQL_ROOT_PASSWORD = "root_dev_pw";

    static final Map<String, Integer> SERVICES = new LinkedHashMap<>();
    static {
        SERVICES.put("identity-service", 8081);
        SERVICES.put("customer-risk-service", 8082);
        SERVICES.put("transaction-service", 8083);
        SERVICES.put("monitoring-service", 8084);
        SERVICES.put("alert-service", 8085);
        SERVICES.put("case-management-service", 8086);
        SERVICES.put("compliance-reporting-service", 8087);
        SERVICES.put("audit-service", 8088);
        SERVICES.put("api-gateway", 8080);
    }

    /** The programs, in the order they start. The business services share one, as in the Docker setup. */
    static final List<String> PROGRAMS = List.of("mysql", "kafka", "discovery", "services", "gateway");

    /** Set these to use a server you run yourself instead (see RUNNING.md). */
    static final String OWN_MYSQL = System.getenv("MYSQL_ADDRESS");
    static final String OWN_KAFKA = System.getenv("KAFKA_BOOTSTRAP_SERVERS");

    record Download(String name, String url, String algorithm, String hash) {

        /** MySQL moves a version to its archive when the next one comes out. Every other address stays the same. */
        String laterUrl() {
            return url.replace("/Downloads/MySQL-8.4/", "/archives/mysql-8.4/");
        }
    }

    static final Download MYSQL_WINDOWS = new Download("MySQL 8.4.13",
            "https://cdn.mysql.com/Downloads/MySQL-8.4/mysql-8.4.13.1-winx64.zip", "SHA-256",
            "b96b13299bd0e74deaf543ae77d7aea5dac57bfae24ae30902d8899912a43382");
    static final Download NODE_WINDOWS = new Download("Node 22.24.0",
            "https://nodejs.org/dist/v22.24.0/node-v22.24.0-win-x64.zip", "SHA-256",
            "4263b6f719b291ceec663d4416100e745429f3981e76eb97d362409e635e3366");
    /** The Python Software Foundation's own package for use without an installer. */
    static final Download PYTHON_WINDOWS = new Download("Python 3.13.17",
            "https://api.nuget.org/v3-flatcontainer/python/3.13.17/python.3.13.17.nupkg", "SHA-256",
            "dce409744b088f94c6e37ba41f8100c384c27e029e843237364c602d30d475e5");

    static final Path PROGRAM_FILES = Path.of(variable("ProgramFiles", "C:\\Program Files"));
    /** Where programs go that were installed without administrator rights. */
    static final Path PROGRAMS_OF_USER = Path.of(variable("LOCALAPPDATA", System.getProperty("user.home")), "Programs");
    static final String KAFKA_VERSION = "4.1.1";
    static final String KAFKA_LOGGING = "-Dlog4j2.configurationFile="
            + ROOT.resolve("tools/run-local/kafka/log4j2.properties").toUri();

    /** Small and fixed, as in docker-compose.yml, because all this runs next to a browser on a laptop. */
    static final List<String> JAVA_OPTIONS = List.of("-Xss512k", "-XX:+UseSerialGC", "-XX:TieredStopAtLevel=1",
            "-XX:MinHeapFreeRatio=10", "-XX:MaxHeapFreeRatio=30", "-XX:+ExitOnOutOfMemoryError");
    /** Everything listens on this computer only, so Windows has no reason to ask about its firewall. */
    static final List<String> SPRING_OPTIONS = List.of("-Dserver.address=127.0.0.1", "-Dfile.encoding=UTF-8",
            "-Deureka.instance.ip-address=127.0.0.1", "-Deureka.instance.prefer-ip-address=true",
            // The defaults suit a large installation: a new service would be found only after a minute or more.
            "-Deureka.server.response-cache-update-interval-ms=1000",
            "-Deureka.client.registry-fetch-interval-seconds=3",
            "-Dspring.cloud.loadbalancer.cache.ttl=3s",
            // The services share one logger, which would print the name of the last one started on every line.
            "-Dlogging.pattern.level=%5p [%X{correlationId:-}]", "-Dlogging.include-application-name=false");
    static final Duration START_TIMEOUT = Duration.ofMinutes(5);

    /** A problem the person can fix. Shown without a stack trace. */
    static class Problem extends RuntimeException {
        Problem(String message) {
            super(message);
        }
    }

    public static void main(String[] args) throws Exception {
        String command = args.length == 0 ? "start" : args[0];
        try {
            switch (command) {
                case "start" -> start();
                case "demo-data" -> demoData(Arrays.copyOfRange(args, 1, args.length));
                case "status" -> status();
                case "check" -> check();
                case "logs" -> logs(args.length > 1 ? args[1] : "services");
                // Only used by this program itself, on Windows; see launch().
                case "spawn" -> spawn(args[1], Files.readAllLines(commandFile(args[1])), Map.of());
                case "stop" -> say(stop() ? "Stopped. Your data is kept." : "It was not running.");
                case "reset" -> reset();
                case "build" -> {
                    mustBeStopped("building");
                    build();
                }
                case "help", "-h", "--help" -> System.out.printf(USAGE, SCRIPT);
                default -> throw new Problem("Unknown command '" + command + "'.\n\n" + USAGE.formatted(SCRIPT));
            }
        } catch (Problem e) {
            System.err.println("\nERROR: " + e.getMessage());
            System.exit(1);
        } catch (FileSystemException e) {
            System.err.println("\nERROR: Could not change " + e.getFile() + " (" + e.getClass().getSimpleName()
                    + ").\nAnother program, such as a virus scanner or an open folder, may be using it. Try again.");
            System.exit(1);
        }
    }

    // ---------- commands ----------

    static void start() throws Exception {
        if (PROGRAMS.stream().filter(RunLocal::isOurs).allMatch(RunLocal::isRunning)) {
            say("Already running at http://localhost:" + PORTAL_PORT + ". To restart it, stop it first: " + SCRIPT
                    + " stop");
            return;
        }
        // Left over from a start that failed or a program that ended by itself.
        stop();
        portsMustBeFree();
        Path mysql = OWN_MYSQL == null ? mysqlHome(true) : null;
        Path kafka = kafkaHome(true);
        if (buildIsOld()) {
            build();
        }

        try {
            startEverything(mysql, kafka);
        } catch (Problem e) {
            stop();
            throw e;
        }
        System.out.printf("""

              FD-AML is running.
                Portal:   http://localhost:%d
                Eureka:   http://localhost:%d
                Sign in:  analyst, investigator, mlro, admin, fraud, auditor or viewer
                Password: Demo@2026!  (the same for every user)

              Load the demo transactions with: %s demo-data
              Stop with: %s stop
              It keeps running in the background after you close this window.
            """, PORTAL_PORT, DISCOVERY_PORT, SCRIPT, SCRIPT);
    }

    static void startEverything(Path mysql, Path kafka) throws Exception {
        say("Starting (about a minute, longer the first time)");
        if (mysql != null) {
            startMysql(mysql);
        }
        if (OWN_KAFKA == null) {
            startKafka(kafka);
        }
        createTopics(kafka);

        launch("discovery", java(96, 64, List.of("-jar", APP.resolve("discovery-server.jar").toString())), Map.of());
        await("Eureka", "discovery", () -> healthy(DISCOVERY_PORT));

        Map<String, String> settings = Map.of("EUREKA_URL", "http://127.0.0.1:" + DISCOVERY_PORT + "/eureka",
                "MYSQL_ADDRESS", OWN_MYSQL == null ? "127.0.0.1:" + MYSQL_PORT : OWN_MYSQL,
                "SPRING_KAFKA_BOOTSTRAP_SERVERS", kafkaAddress());
        launch("services", java(384, 96, List.of(
                "-Dspring.datasource.hikari.maximum-pool-size=5", "-Dspring.datasource.hikari.minimum-idle=1",
                "-Dserver.tomcat.threads.max=20", "-Dserver.tomcat.threads.min-spare=2",
                "-Dspring.kafka.listener.concurrency=1",
                // Windows ends programs without a goodbye. Kafka then holds their messages back for this long.
                "-Dspring.kafka.consumer.properties.session.timeout.ms=10000",
                "-cp", APP.resolve("launcher.jar") + File.pathSeparator + APP.resolve("lib") + File.separator + "*",
                "com.fdaml.local.LocalServicesLauncher", APP.resolve("services").toString())), settings);
        List<Integer> ports = SERVICES.entrySet().stream().filter(s -> !s.getKey().equals("api-gateway"))
                .map(Map.Entry::getValue).toList();
        await("Business services", "services", () -> ports.stream().allMatch(RunLocal::healthy));

        launch("gateway", java(128, 64, List.of("-Dfdaml.portal.port=" + PORTAL_PORT,
                "-Dfdaml.portal.directory=" + slashes(APP.resolve("portal")),
                "-jar", APP.resolve("api-gateway.jar").toString())), settings);
        await("Gateway and portal", "gateway", () -> healthy(SERVICES.get("api-gateway")) && gatewayFindsServices());
    }

    /** A Java program with a fixed heap and code cache, in MB. */
    static List<String> java(int heap, int codeCache, List<String> arguments) {
        List<String> command = new ArrayList<>(List.of(javaTool("java"), "-Xms32m", "-Xmx" + heap + "m",
                "-XX:ReservedCodeCacheSize=" + codeCache + "m"));
        command.addAll(JAVA_OPTIONS);
        command.addAll(SPRING_OPTIONS);
        command.addAll(arguments);
        return command;
    }

    /** Starts a program in the background, with its output in logs/. */
    static void launch(String name, List<String> command, Map<String, String> environment) throws Exception {
        Files.createDirectories(LOGS);
        Files.createDirectories(PROCESSES);
        Files.deleteIfExists(processFile(name));
        Path log = log(name);
        if (Files.exists(log)) {
            Files.move(log, LOGS.resolve(name + ".previous.log"), StandardCopyOption.REPLACE_EXISTING);
        }
        if (!WINDOWS) {
            spawn(name, command, environment);
            return;
        }
        // Closing a window on Windows ends every program that uses it. javaw has no window, and neither do the
        // programs it starts, so it starts them.
        // The command travels in a file, because Java on Windows would replace "lib\*" in arguments with file names.
        Files.write(commandFile(name), command);
        ProcessBuilder builder = new ProcessBuilder(javaTool("javaw"),
                ROOT.resolve("tools/run-local/RunLocal.java").toString(), "spawn", name).directory(ROOT.toFile()).redirectErrorStream(true)
                .redirectOutput(LOGS.resolve("spawn.log").toFile());
        builder.environment().putAll(environment);
        if (builder.start().waitFor() != 0 || !Files.exists(processFile(name))) {
            throw new Problem("Could not start " + name + ":\n" + Files.readString(LOGS.resolve("spawn.log")));
        }
    }

    static void spawn(String name, List<String> command, Map<String, String> environment) throws IOException {
        ProcessBuilder builder = new ProcessBuilder(command).directory(HOME.toFile()).redirectErrorStream(true)
                .redirectOutput(log(name).toFile());
        builder.environment().putAll(environment);
        Process process = builder.start();
        process.getOutputStream().close();
        Files.writeString(processFile(name), process.pid() + "\n" + startTime(process.toHandle()));
    }

    interface Check {
        boolean ok() throws Exception;
    }

    /** Waits until the check passes. Fails early if the program behind it ends. */
    static void await(String title, String program, Check check) throws Exception {
        long begin = System.nanoTime();
        while (true) {
            boolean running = !isOurs(program) || isRunning(program);
            long seconds = (System.nanoTime() - begin) / 1_000_000_000;
            if (running && check.ok()) {
                System.out.printf("\r   %-20s ready after %d s   %n", title, seconds);
                return;
            }
            if (!running || seconds > START_TIMEOUT.toSeconds()) {
                System.out.println("\n\n   The last lines of its log:");
                lastLogLines(program, 40).forEach(System.out::println);
                throw new Problem(title + (running ? " was not ready after " + START_TIMEOUT.toMinutes() + " minutes."
                        : " stopped while starting.") + " The log above says why; the whole log is " + log(program));
            }
            System.out.printf("\r   %-20s waiting... %d s", title, seconds);
            System.out.flush();
            Thread.sleep(500);
        }
    }

    /** Ends what this script started, last started first. Returns false if nothing was running. */
    static boolean stop() throws Exception {
        boolean any = false;
        for (String name : PROGRAMS.reversed()) {
            Optional<ProcessHandle> running = running(name);
            if (running.isPresent()) {
                any = true;
                System.out.println("   Stopping " + name);
                ProcessHandle process = running.get();
                if (name.equals("mysql")) {
                    askMysqlToStop();
                } else {
                    process.destroy();
                }
                try {
                    process.onExit().get(30, TimeUnit.SECONDS);
                } catch (TimeoutException e) {
                    process.destroyForcibly();
                    process.onExit().get(10, TimeUnit.SECONDS);
                }
            }
            Files.deleteIfExists(processFile(name));
        }
        return any;
    }

    static void reset() throws Exception {
        stop();
        deleteTree(DATA);
        say("Stopped, and deleted the data. The next start begins with a fresh database.");
    }

    static void status() {
        List<String> lines = new ArrayList<>();
        if (OWN_MYSQL == null) {
            lines.add(state("mysql", MYSQL_PORT, isRunning("mysql") && answers(MYSQL_PORT)));
        }
        if (OWN_KAFKA == null) {
            lines.add(state("kafka", KAFKA_PORT, isRunning("kafka") && answers(KAFKA_PORT)));
        }
        lines.add(state("discovery-server", DISCOVERY_PORT, isRunning("discovery") && healthy(DISCOVERY_PORT)));
        SERVICES.forEach((service, port) -> lines.add(state(service, port,
                isRunning(service.equals("api-gateway") ? "gateway" : "services") && healthy(port))));
        lines.forEach(System.out::println);
        long ready = lines.stream().filter(line -> line.endsWith(" ready")).count();
        System.out.printf("   %d of %d ready%n", ready, lines.size());
        if (ready == lines.size()) {
            System.out.println("   Portal: http://localhost:" + PORTAL_PORT);
        }
    }

    static String state(String name, int port, boolean ready) {
        return "   %-26s %-6d %s".formatted(name, port, ready ? "ready" : "STOPPED");
    }

    static void logs(String name) throws IOException {
        if (!PROGRAMS.contains(name)) {
            throw new Problem("There is no log '" + name + "'. Use one of: " + String.join(", ", PROGRAMS));
        }
        if (!Files.exists(log(name))) {
            throw new Problem("There is no log yet. Start the system first: " + SCRIPT);
        }
        lastLogLines(name, 200).forEach(System.out::println);
        System.out.println("\n   The whole log: " + log(name));
    }

    static void check() throws Exception {
        say("Programs (nothing is downloaded or started by this command)");
        System.out.println("   Java:   " + System.getProperty("java.version") + ", " + System.getProperty("java.home"));
        nodeFolder(false);
        mavenFolder();
        if (OWN_MYSQL == null) {
            mysqlHome(false);
        } else {
            System.out.println("   MySQL:  yours at " + OWN_MYSQL + " (MYSQL_ADDRESS)");
        }
        kafkaHome(false);
        if (OWN_KAFKA != null) {
            System.out.println("           for creating topics only; the broker is yours at " + OWN_KAFKA);
        }
        python(false);
    }

    static void demoData(String[] options) throws Exception {
        if (!healthy(SERVICES.get("api-gateway"))) {
            throw new Problem("The system is not running. Start it first: " + SCRIPT);
        }
        List<String> command = new ArrayList<>(python(true));
        // Not "localhost": Windows tries its IPv6 address first and waits about 2 seconds for every request.
        command.addAll(List.of("tools/demo-data/generate_transactions.py", "--base-url", "http://127.0.0.1:8080"));
        command.addAll(List.of(options));
        int exit = run(ROOT, command);
        if (exit != 0) {
            System.exit(exit);
        }
    }

    // ---------- MySQL ----------

    static void startMysql(Path home) throws Exception {
        Path data = DATA.resolve("mysql");
        Path ready = DATA.resolve("mysql-ready");
        // --no-defaults: the settings of an installed MySQL, such as its data folder, must not apply to this copy.
        List<String> server = new ArrayList<>(List.of(program(home, "mysqld"), "--no-defaults", "--basedir=" + home,
                "--datadir=" + data));
        if (System.getProperty("user.name").equals("root")) {
            server.add("--user=root");
        }
        boolean first = !Files.exists(ready);
        if (first) {
            // An earlier first start that did not finish leaves files MySQL cannot use.
            deleteTree(data);
            Files.createDirectories(DATA);
            Files.createDirectories(LOGS);
            List<String> initialize = new ArrayList<>(server);
            initialize.addAll(List.of("--initialize-insecure", WINDOWS ? "--console" : "--log-error-verbosity=1"));
            System.out.println("   Creating the MySQL data folder");
            Process process = new ProcessBuilder(initialize).redirectErrorStream(true)
                    .redirectOutput(log("mysql").toFile()).start();
            if (process.waitFor() != 0) {
                lastLogLines("mysql", 40).forEach(System.out::println);
                throw new Problem("MySQL could not create its data folder (exit code " + process.exitValue() + ")."
                        + (WINDOWS ? VC_RUNTIME_HELP : " The log is " + log("mysql")));
            }
        }
        // The same small caches as in docker-compose.yml: about 200 MB instead of 500 MB.
        server.addAll(List.of("--port=" + MYSQL_PORT, "--bind-address=127.0.0.1", "--default-time-zone=+00:00",
                "--performance-schema=OFF", "--mysqlx=OFF", "--skip-log-bin", "--innodb-buffer-pool-size=64M",
                "--innodb-log-buffer-size=8M", "--max-connections=80", "--table-open-cache=300",
                "--table-definition-cache=400"));
        // Relative to the data folder: a socket's whole path may only have about 100 characters.
        server.addAll(WINDOWS ? List.of("--console", "--no-monitor") : List.of("--socket=mysql.sock"));
        launch("mysql", server, Map.of());
        String password = first ? "" : MYSQL_ROOT_PASSWORD;
        await("MySQL", "mysql", () -> answers(MYSQL_PORT)
                && mysql(home, "mysqladmin", password, null, ProcessBuilder.Redirect.DISCARD, "ping") == 0);
        if (first) {
            Path root = Files.writeString(DATA.resolve("root.sql"),
                    "ALTER USER 'root'@'localhost' IDENTIFIED BY '" + MYSQL_ROOT_PASSWORD + "';\n");
            for (Path script : List.of(ROOT.resolve("infra/mysql/init/01-schemas.sql"), root)) {
                if (mysql(home, "mysql", "", script, ProcessBuilder.Redirect.INHERIT) != 0) {
                    throw new Problem("Creating the MySQL databases failed. The error above says why.");
                }
            }
            Files.delete(root);
            Files.writeString(ready, home.toString());
        }
    }

    static final String VC_RUNTIME_HELP = """
             If there is no
            message above, Windows is probably missing the Microsoft Visual C++ runtime that MySQL needs. Install it with
                winget install Microsoft.VCRedist.2015+.x64
            and try again.""";

    static int mysql(Path home, String program, String password, Path input, ProcessBuilder.Redirect output,
                     String... arguments) throws Exception {
        List<String> command = new ArrayList<>(List.of(program(home, program), "--no-defaults", "--protocol=TCP",
                "--host=127.0.0.1", "--port=" + MYSQL_PORT, "--user=root"));
        command.addAll(List.of(arguments));
        ProcessBuilder builder = new ProcessBuilder(command).redirectOutput(output).redirectError(output);
        if (input != null) {
            builder.redirectInput(input.toFile());
        }
        builder.environment().put("MYSQL_PWD", password);
        return builder.start().waitFor();
    }

    static void askMysqlToStop() throws Exception {
        Path ready = DATA.resolve("mysql-ready");
        if (Files.exists(ready)) {
            mysql(Path.of(Files.readString(ready)), "mysqladmin", MYSQL_ROOT_PASSWORD, null,
                    ProcessBuilder.Redirect.DISCARD, "shutdown");
        } else {
            running("mysql").ifPresent(ProcessHandle::destroy);
        }
    }

    /** An installed MySQL 8 or 9, or else a download. Only its programs are used, never its server or data. */
    static Path mysqlHome(boolean download) throws Exception {
        List<Path> places = new ArrayList<>();
        addVariable(places, "MYSQL_HOME");
        onPath("mysqld").ifPresent(file -> places.add(file.getParent().getParent()));
        if (WINDOWS) {
            // The service knows where its program is, wherever that may be.
            Matcher services = Pattern.compile("(?im)^\\s+ImagePath\\s+REG_\\w+\\s+\"?([^\"\\r\\n]*?(mysqld|mariadbd)\\.exe)").matcher(
                    output(true, List.of("reg", "query", "HKLM\\SYSTEM\\CurrentControlSet\\Services", "/s", "/v", "ImagePath")));
            while (services.find()) {
                places.add(Path.of(services.group(1)).getParent().getParent());
            }
            places.addAll(search("mysql"));
        } else {
            for (String brew : List.of("/opt/homebrew/opt", "/usr/local/opt")) {
                places.add(Path.of(brew, "mysql@8.4"));
                places.add(Path.of(brew, "mysql@8.0"));
                places.add(Path.of(brew, "mysql"));
            }
            places.add(Path.of("/usr/local/mysql"));
            places.add(Path.of("/usr"));
        }
        for (Path home : new LinkedHashSet<>(places)) {
            if (!Files.exists(Path.of(program(home, "mysqld")))) {
                continue;
            }
            String version = output(List.of(program(home, "mysqld"), "--no-defaults", "--version"));
            String problem = version.contains("MariaDB") ? "this is MariaDB, not MySQL"
                    : !version.matches("(?s).* [89]\\.\\d.*") ? "MySQL 8 or 9 is needed, and this says: " + version
                    : !Files.exists(Path.of(program(home, "mysql"))) || !Files.exists(Path.of(program(home, "mysqladmin")))
                    ? "mysql or mysqladmin is missing from its bin folder" : "";
            if (problem.isEmpty()) {
                System.out.println("   MySQL:  found " + version.replaceFirst("(?s).*? ([89]\\.[0-9.]+).*", "$1") + ", " + home
                        + " (runs as a separate copy on port " + MYSQL_PORT + ")");
                return home;
            }
            System.out.println("   MySQL:  skipped " + home + ": " + problem);
        }
        if (!WINDOWS) {
            throw new Problem("MySQL 8 or 9 was not found. Install it (macOS: brew install mysql@8.4, Ubuntu: sudo apt install "
                    + "mysql-server) and try again.");
        }
        String server = mysqlServerVersion(3306);
        if (!server.isEmpty()) {
            System.out.println("   MySQL:  a server on port 3306 says it is version " + server + ", but its folder was not found.\n"
                    + "           To see the folder, run this in it: SELECT @@basedir;");
        }
        howToPoint("MYSQL_HOME", "C:\\Program Files\\MySQL\\MySQL Server 8.4");
        return downloaded("MySQL:  ", MYSQL_WINDOWS, download);
    }

    /** What a MySQL server says first to anyone who connects, before any password. Empty if there is none. */
    static String mysqlServerVersion(int port) {
        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress("127.0.0.1", port), 1000);
            socket.setSoTimeout(2000);
            byte[] greeting = socket.getInputStream().readNBytes(5);
            StringBuilder version = new StringBuilder();
            // After the packet's length and number comes protocol 10, then the version up to a zero.
            for (int c; greeting.length == 5 && greeting[4] == 10 && version.length() < 100
                    && (c = socket.getInputStream().read()) > 0; ) {
                version.append((char) c);
            }
            return version.toString();
        } catch (IOException none) {
            return "";
        }
    }

    // ---------- Kafka ----------

    static String kafkaAddress() {
        return OWN_KAFKA == null ? "127.0.0.1:" + KAFKA_PORT : OWN_KAFKA;
    }

    static void startKafka(Path home) throws Exception {
        Path data = DATA.resolve("kafka");
        Files.createDirectories(DATA);
        // One small KRaft broker, as in docker-compose.yml.
        Path settings = Files.writeString(DATA.resolve("kafka.properties"), """
                node.id=1
                process.roles=broker,controller
                listeners=PLAINTEXT://127.0.0.1:%1$d,CONTROLLER://127.0.0.1:%2$d
                advertised.listeners=PLAINTEXT://127.0.0.1:%1$d
                listener.security.protocol.map=CONTROLLER:PLAINTEXT,PLAINTEXT:PLAINTEXT
                controller.listener.names=CONTROLLER
                controller.quorum.voters=1@127.0.0.1:%2$d
                inter.broker.listener.name=PLAINTEXT
                offsets.topic.replication.factor=1
                offsets.topic.num.partitions=5
                transaction.state.log.replication.factor=1
                transaction.state.log.min.isr=1
                transaction.state.log.num.partitions=1
                auto.create.topics.enable=false
                num.network.threads=2
                num.io.threads=4
                log.dirs=%3$s
                # Windows does not let Kafka rename or delete a file that is in use, and Kafka stops when that fails
                # (KAFKA-19438). So nothing is cleaned up here. The demo data is small, and "reset" deletes it all.
                log.cleaner.enable=false
                log.retention.ms=-1
                log.retention.bytes=-1
                metadata.max.retention.bytes=-1
                metadata.max.retention.ms=-1
                metadata.log.max.snapshot.interval.ms=0
                metadata.log.max.record.bytes.between.snapshots=1000000000
                """.formatted(KAFKA_PORT, KAFKA_CONTROLLER_PORT, slashes(data)));
        // Kafka's own Windows scripts fail in folders with a long path or a space, so Java is started directly.
        List<String> kafka = List.of(javaTool("java"), "-Xms64m", "-Xmx256m", "-XX:+UseSerialGC",
                "-XX:TieredStopAtLevel=1", KAFKA_LOGGING,
                "-cp", home.resolve("libs") + File.separator + "*");
        if (!Files.exists(data.resolve("meta.properties"))) {
            ByteBuffer id = ByteBuffer.allocate(16);
            UUID random = UUID.randomUUID();
            id.putLong(random.getMostSignificantBits()).putLong(random.getLeastSignificantBits());
            // Kafka refuses an ID that starts with a dash.
            String cluster = "k" + Base64.getUrlEncoder().withoutPadding().encodeToString(id.array()).substring(1);
            List<String> format = new ArrayList<>(kafka);
            format.addAll(List.of("kafka.tools.StorageTool", "format", "-t", cluster, "-c", settings.toString()));
            mustWork(ROOT, format, "Kafka could not create its data folder.");
        }
        List<String> server = new ArrayList<>(kafka);
        server.addAll(List.of("kafka.Kafka", settings.toString()));
        launch("kafka", server, Map.of());
        await("Kafka", "kafka", () -> answers(KAFKA_PORT));
    }

    static void createTopics(Path home) throws Exception {
        // Only the last lines matter if it fails, and Kafka's client is talkative.
        mustWork(ROOT, List.of(javaTool("java"), KAFKA_LOGGING, "-cp", home.resolve("libs") + File.separator + "*",
                "tools/run-local/CreateTopics.java", kafkaAddress()), "Creating the Kafka topics failed.");
    }

    /** An installed Kafka that supports KRaft as used here, or else the libraries of one from the Maven repository. */
    static Path kafkaHome(boolean download) throws Exception {
        List<Path> places = new ArrayList<>();
        addVariable(places, "KAFKA_HOME");
        onPath(WINDOWS ? "kafka-server-start.bat" : "kafka-server-start.sh").ifPresent(file -> places.add(
                WINDOWS ? file.getParent().getParent().getParent() : file.getParent().getParent()));
        places.addAll(search("kafka"));
        if (!WINDOWS) {
            places.addAll(List.of(Path.of("/opt/homebrew/opt/kafka/libexec"), Path.of("/usr/local/opt/kafka/libexec")));
        }
        for (Path home : places) {
            Optional<Path> client = folders(home.resolve("libs"), "kafka-clients-4.").stream().findFirst();
            if (client.isPresent()) {
                System.out.println("   Kafka:  found "
                        + client.get().getFileName().toString().replaceAll("kafka-clients-|\\.jar", "") + ", " + home
                        + (OWN_KAFKA == null ? " (runs as a separate copy on port " + KAFKA_PORT + ")" : ""));
                return home;
            }
        }
        return kafkaFromMaven(download);
    }

    /** Kafka is a set of Java libraries, which a company's own Maven repository has too. See tools/run-local/kafka/pom.xml. */
    static Path kafkaFromMaven(boolean download) throws Exception {
        Path home = TOOLS.resolve("kafka-" + KAFKA_VERSION);
        if (Files.exists(home)) {
            System.out.println("   Kafka:  using Kafka " + KAFKA_VERSION + " fetched earlier with Maven");
        } else if (!download) {
            System.out.println("   Kafka:  not installed; Maven would fetch Kafka " + KAFKA_VERSION
                    + " like the other libraries");
        } else {
            System.out.println("   Kafka:  not installed, fetching Kafka " + KAFKA_VERSION + " with Maven, about 45 MB");
            Path unfinished = TOOLS.resolve("unfinished-kafka");
            deleteTree(unfinished);
            maven("Fetching Kafka with Maven failed. If your network blocks the public Maven repository, see 'On a company "
                    + "computer' in RUNNING.md.", "-f", "tools/run-local/kafka/pom.xml",
                    "org.apache.maven.plugins:maven-dependency-plugin:copy-dependencies");
            Files.move(unfinished, home);
        }
        return home;
    }

    // ---------- other programs ----------

    /** The folder with node and npm. */
    static Path nodeFolder(boolean download) throws Exception {
        List<Path> places = new ArrayList<>();
        onPath("node").ifPresent(file -> places.add(file.getParent()));
        if (WINDOWS) {
            places.add(PROGRAM_FILES.resolve("nodejs"));
        }
        for (Path folder : places) {
            Path node = folder.resolve(WINDOWS ? "node.exe" : "node");
            String version = Files.exists(node) ? output(List.of(node.toString(), "--version")) : "";
            if (version.matches("v(20\\.(19|[2-9]\\d)|22\\.(1[2-9]|[2-9]\\d)|2[4-9]|[3-9]\\d)\\..*")) {
                System.out.println("   Node:   found " + version + ", " + folder);
                return folder;
            }
        }
        if (!WINDOWS) {
            throw new Problem("Node 20.19 or newer was not found. Install it from https://nodejs.org and try again.");
        }
        return downloaded("Node:   ", NODE_WINDOWS, download);
    }

    /** Runs the installed Maven, or else the wrapper in this repository, which downloads one. */
    static void maven(String problem, String... arguments) throws Exception {
        Optional<Path> folder = mavenFolder();
        // By name and not by path, because the Command Prompt has trouble with quotes around a path with a space.
        String program = folder.isPresent() ? "mvn" : WINDOWS ? ".\\mvnw.cmd" : "./mvnw";
        List<String> command = shell(program, "-B", "-q");
        command.addAll(List.of(arguments));
        mustWork(ROOT, folder.orElse(null), command, problem);
    }

    /** The bin folder of an installed Maven. The version is in a file name, so nothing has to be started to know it. */
    static Optional<Path> mavenFolder() {
        if (mavenFolder != null) {
            return mavenFolder;
        }
        String program = WINDOWS ? "mvn.cmd" : "mvn";
        List<Path> places = new ArrayList<>();
        addVariable(places, "MAVEN_HOME");
        addVariable(places, "M2_HOME");
        onPath(program).ifPresent(file -> places.add(file.getParent().getParent()));
        places.addAll(search("apache-maven", "apache maven", "maven"));
        if (WINDOWS) {
            // IntelliJ IDEA has a complete Maven inside.
            for (Path parent : List.of(PROGRAM_FILES.resolve("JetBrains"), PROGRAMS_OF_USER)) {
                folders(parent, "IntelliJ").forEach(idea -> places.add(idea.resolve("plugins/maven/lib/maven3")));
            }
        }
        mavenFolder = Optional.empty();
        for (Path home : new LinkedHashSet<>(places)) {
            String version = folders(home.resolve("lib"), "maven-core-").stream().findFirst()
                    .map(file -> file.getFileName().toString().replaceAll("maven-core-|\\.jar", "")).orElse("");
            if (version.isEmpty() || !Files.exists(home.resolve("bin").resolve(program))) {
                continue;
            }
            // Spring Boot needs 3.6.3.
            if (version.matches("(3\\.6\\.[3-9]|3\\.([89]|\\d\\d)|[4-9]\\.).*")) {
                System.out.println("   Maven:  found " + version + ", " + home);
                mavenFolder = Optional.of(home.resolve("bin"));
                return mavenFolder;
            }
            System.out.println("   Maven:  skipped " + version + " in " + home + ", because 3.6.3 or newer is needed");
        }
        System.out.println("   Maven:  not found; the Maven wrapper would download it for the build");
        howToPoint("MAVEN_HOME", "C:\\apache-maven-3.9.11");
        return mavenFolder;
    }

    private static Optional<Path> mavenFolder;

    /** "python3" and "python" on Windows can be stubs that open the Microsoft Store, so each has to prove it runs. */
    static List<String> python(boolean download) throws Exception {
        for (List<String> candidate : List.of(List.of("py", "-3"), List.of("python3"), List.of("python"))) {
            List<String> check = new ArrayList<>(candidate);
            check.addAll(List.of("-c", "import sys; print('found' if sys.version_info >= (3, 9) else 'old')"));
            if (output(check).equals("found")) {
                System.out.println("   Python: found, " + String.join(" ", candidate));
                return candidate;
            }
        }
        if (!WINDOWS) {
            throw new Problem("Loading the demo data needs Python 3.9 or newer. Install it and try again.");
        }
        return List.of(downloaded("Python: ", PYTHON_WINDOWS, download).resolve("tools/python.exe").toString());
    }

    /** What a program prints, or nothing if it does not exist, fails or hangs. */
    static String output(List<String> command) throws Exception {
        return output(false, command);
    }

    static String output(boolean evenIfItFails, List<String> command) throws Exception {
        try {
            Path answer = Files.createTempFile("run-local", ".txt");
            Process process = new ProcessBuilder(command).redirectError(ProcessBuilder.Redirect.DISCARD)
                    .redirectOutput(answer.toFile()).start();
            process.getOutputStream().close();
            boolean ended = process.waitFor(20, TimeUnit.SECONDS);
            if (!ended) {
                process.destroyForcibly().waitFor();
            }
            String text = new String(Files.readAllBytes(answer), StandardCharsets.UTF_8).trim();
            Files.deleteIfExists(answer);
            return ended && (evenIfItFails || process.exitValue() == 0) ? text : "";
        } catch (IOException notInstalled) {
            return "";
        }
    }

    static Optional<Path> onPath(String name) {
        String file = WINDOWS && !name.contains(".") ? name + ".exe" : name;
        for (String folder : searchPath().split(File.pathSeparator)) {
            try {
                Path candidate = Path.of(folder.replace("\"", "")).resolve(file);
                if (!folder.isBlank() && Files.isRegularFile(candidate)) {
                    return Optional.of(candidate.toRealPath());
                }
            } catch (IOException | InvalidPathException unusable) {
                // Try the next folder.
            }
        }
        return Optional.empty();
    }

    /** The PATH of this window, then the one in Windows' settings, which is newer if the window was open for a while. */
    static String searchPath() {
        if (searchPath == null) {
            searchPath = variable("PATH", "");
            for (String key : WINDOWS ? List.of("HKCU\\Environment",
                    "HKLM\\SYSTEM\\CurrentControlSet\\Control\\Session Manager\\Environment") : List.<String>of()) {
                try {
                    Matcher path = Pattern.compile("REG_\\w+\\s+(.*)").matcher(
                            output(List.of("reg", "query", key, "/v", "Path")));
                    if (path.find()) {
                        searchPath += File.pathSeparator + Pattern.compile("%([^%]+)%").matcher(path.group(1).trim())
                                .replaceAll(name -> Matcher.quoteReplacement(variable(name.group(1), "")));
                    }
                } catch (Exception unknown) {
                    // The PATH of this window has to do.
                }
            }
        }
        return searchPath;
    }

    private static String searchPath;

    /** Folders with a name that starts like this, and the folders in them, in the places where people put programs. */
    static List<Path> search(String... names) {
        Path user = Path.of(System.getProperty("user.home"));
        List<Path> parents = new ArrayList<>();
        if (WINDOWS) {
            parents.addAll(List.of(PROGRAM_FILES, Path.of(variable("ProgramFiles(x86)", "C:\\Program Files (x86)")),
                    PROGRAMS_OF_USER, PROGRAMS_OF_USER.getParent(), Path.of("C:\\tools"),
                    Path.of("C:\\ProgramData\\chocolatey\\lib"), Path.of("C:\\wamp64\\bin"), Path.of("C:\\laragon\\bin"),
                    Path.of("C:\\"), Path.of("D:\\"), Path.of("E:\\"), user.resolve("scoop/apps")));
        } else {
            parents.add(Path.of("/opt"));
        }
        parents.add(user);
        for (String folder : List.of("tools", "Tools", "Downloads", "Documents", "Desktop")) {
            parents.add(user.resolve(folder));
        }
        // Next to this repository, or higher up.
        for (Path parent = ROOT.getParent(); parent != null; parent = parent.getParent()) {
            parents.add(parent);
        }
        List<Path> found = new ArrayList<>();
        for (Path parent : new LinkedHashSet<>(parents)) {
            for (String name : names) {
                for (Path folder : folders(parent, name)) {
                    found.add(folder);
                    found.addAll(folders(folder, ""));
                }
            }
        }
        return found;
    }

    static void howToPoint(String variable, String example) {
        if (WINDOWS) {
            System.out.println("           Looked in " + variable + ", the PATH, Program Files, C:\\, D:\\, E:\\, C:\\tools, your user folder,\n"
                    + "           its Downloads, Documents and Desktop, and next to this repository. If it is elsewhere, set its\n"
                    + "           folder and try again:\n"
                    + "               PowerShell:  $env:" + variable + " = \"" + example + "\"\n"
                    + "               Git Bash:    export " + variable + "='" + example + "'");
        }
    }

    static String variable(String name, String otherwise) {
        String value = System.getenv(name);
        return value == null ? otherwise : value;
    }

    static void addVariable(List<Path> places, String name) {
        String value = System.getenv(name);
        if (value != null && !value.isBlank()) {
            // Also right if it names the bin folder or the program itself.
            Path place = Path.of(value.trim().replace("\"", ""));
            for (int i = 0; i < 3 && place != null; i++, place = place.getParent()) {
                places.add(place);
            }
        }
    }

    /** What is in a folder with a name that starts like this, newest version first. Empty if the folder is missing. */
    static List<Path> folders(Path parent, String start) {
        try (Stream<Path> children = Files.list(parent)) {
            return children.filter(child -> child.getFileName().toString().toLowerCase(Locale.ROOT)
                            .startsWith(start.toLowerCase(Locale.ROOT)))
                    .sorted(Comparator.reverseOrder()).toList();
        } catch (IOException missing) {
            return List.of();
        }
    }

    /** On Windows a program is an .exe in bin; elsewhere mysqld can be in sbin or libexec instead. */
    static String program(Path home, String name) {
        for (String folder : List.of("bin", "sbin", "libexec")) {
            Path file = home.resolve(folder).resolve(name + (WINDOWS ? ".exe" : ""));
            if (Files.exists(file)) {
                return file.toString();
            }
        }
        return home.resolve("bin").resolve(name).toString();
    }

    /** The unpacked folder of a download in .run-local/tools, downloaded now if needed and wanted. */
    static Path downloaded(String title, Download what, boolean download) throws Exception {
        String file = what.url().substring(what.url().lastIndexOf('/') + 1);
        Path folder = TOOLS.resolve(file.replaceFirst("\\.(zip|nupkg)$", ""));
        if (Files.exists(folder)) {
            System.out.println("   " + title + "using the earlier download of " + what.name());
            return content(folder);
        }
        if (!download) {
            System.out.println("   " + title + "not found; would download " + what.name() + " from " + what.url());
            return folder;
        }
        System.out.println("   " + title + "not found, downloading " + what.name() + " from " + what.url());
        Files.createDirectories(TOOLS);
        Path archive = TOOLS.resolve(file);
        try {
            fetch(what.url(), archive);
        } catch (IOException e) {
            try {
                if (what.laterUrl().equals(what.url())) {
                    throw e;
                }
                fetch(what.laterUrl(), archive);
            } catch (IOException again) {
                Files.deleteIfExists(archive);
                throw new Problem("Downloading " + what.name() + " failed: " + again.getMessage() + "\nCheck the internet "
                        + "connection (VPN, proxy) and try again. If your network blocks it, install the program "
                        + "yourself; see RUNNING.md.");
            }
        }
        if (!hash(archive, what.algorithm()).equals(what.hash())) {
            Files.delete(archive);
            throw new Problem("The download of " + what.name() + " is damaged or not the expected file. Try again.");
        }
        System.out.println("      Unpacking");
        Path unfinished = TOOLS.resolve("unpacking");
        deleteTree(unfinished);
        Files.createDirectories(unfinished);
        // Windows has its own tar, which also reads zip files. Another tar on the PATH, such as Git's, may not.
        String tar = WINDOWS ? Path.of(System.getenv("SystemRoot"), "System32", "tar.exe").toString() : "tar";
        if (run(unfinished, List.of(tar, "-xf", ".." + File.separator + file)) != 0) {
            throw new Problem("Unpacking " + archive + " failed.");
        }
        // Debugging data, which is more than half of MySQL's 1.2 GB.
        try (Stream<Path> files = Files.walk(unfinished)) {
            for (Path debugging : files.filter(path -> path.toString().endsWith(".pdb")).toList()) {
                Files.delete(debugging);
            }
        }
        Files.move(unfinished, folder);
        Files.delete(archive);
        return content(folder);
    }

    /**
     * On Windows this uses Windows' own curl, which trusts the same certificates as the browser. Company networks often
     * use their own certificate, which Java does not know, and block the servers that say whether a certificate was
     * withdrawn. The options are explained in run-local.cmd. The file's hash is checked afterwards.
     */
    static void fetch(String url, Path file) throws Exception {
        if (WINDOWS) {
            String curl = Path.of(System.getenv("SystemRoot"), "System32", "curl.exe").toString();
            for (String option : List.of("--ssl-revoke-best-effort", "--ssl-no-revoke")) {
                if (run(ROOT, List.of(curl, "--fail", "--location", option, "--output", file.toString(), url)) == 0) {
                    return;
                }
            }
            throw new IOException("curl could not download " + url + " (its message is above)");
        }
        URLConnection connection = URI.create(url).toURL().openConnection();
        connection.setConnectTimeout(30_000);
        connection.setReadTimeout(60_000);
        try (InputStream in = connection.getInputStream()) {
            Files.copy(in, file, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    static String hash(Path file, String algorithm) throws Exception {
        MessageDigest digest = MessageDigest.getInstance(algorithm);
        try (InputStream in = new DigestInputStream(Files.newInputStream(file), digest)) {
            in.transferTo(OutputStream.nullOutputStream());
        }
        return HexFormat.of().formatHex(digest.digest());
    }

    /**
     * Makes Maven and npm trust the certificates Windows trusts, for company networks that use their own. Maven only
     * gets this when Java's own list is not enough: Windows' list can lack public certificates it has not needed yet.
     */
    static void trustWindowsCertificates(Map<String, String> environment) {
        environment.put("NODE_USE_SYSTEM_CA", "1");
        if (mavenNeedsWindowsCertificates == null) {
            mavenNeedsWindowsCertificates = false;
            try {
                URLConnection connection = URI.create("https://repo.maven.apache.org/maven2/").toURL().openConnection();
                connection.setConnectTimeout(15_000);
                connection.setReadTimeout(15_000);
                connection.connect();
            } catch (SSLException unknownCertificate) {
                System.out.println("   This network uses its own certificate, so Maven will use the ones Windows trusts");
                mavenNeedsWindowsCertificates = true;
            } catch (IOException blocked) {
                // Maven can then only use a company's own repository, whose certificate Windows is most likely to know.
                mavenNeedsWindowsCertificates = true;
            }
        }
        if (mavenNeedsWindowsCertificates && !environment.getOrDefault("MAVEN_OPTS", "").contains("trustStore")) {
            environment.merge("MAVEN_OPTS", "-Djavax.net.ssl.trustStore=NONE -Djavax.net.ssl.trustStoreType=Windows-ROOT",
                    (own, ours) -> own + " " + ours);
        }
    }

    private static Boolean mavenNeedsWindowsCertificates;

    /** Most archives hold one folder with everything in it. */
    static Path content(Path folder) throws IOException {
        try (Stream<Path> children = Files.list(folder)) {
            List<Path> all = children.toList();
            return all.size() == 1 && Files.isDirectory(all.get(0)) ? all.get(0) : folder;
        }
    }

    // ---------- build ----------

    /** True when a source file is newer than the last build, or there is none. */
    static boolean buildIsOld() throws IOException {
        if (!Files.exists(BUILT)) {
            return true;
        }
        long built = Files.getLastModifiedTime(BUILT).toMillis();
        Set<String> skipped = Set.of("target", "node_modules", "dist", "docs", "infra", "tools");
        boolean[] newer = {false};
        Files.walkFileTree(ROOT, new SimpleFileVisitor<>() {
            @Override
            public FileVisitResult preVisitDirectory(Path dir, BasicFileAttributes attributes) {
                String name = dir.getFileName() == null ? "" : dir.getFileName().toString();
                boolean skip = !dir.equals(ROOT) && (name.startsWith(".") || skipped.contains(name));
                return skip ? FileVisitResult.SKIP_SUBTREE : FileVisitResult.CONTINUE;
            }

            @Override
            public FileVisitResult visitFile(Path file, BasicFileAttributes attributes) {
                boolean source = !file.getParent().equals(ROOT) || file.endsWith("pom.xml");
                if (source && attributes.lastModifiedTime().toMillis() > built) {
                    newer[0] = true;
                    return FileVisitResult.TERMINATE;
                }
                return FileVisitResult.CONTINUE;
            }
        });
        return newer[0];
    }

    static void build() throws Exception {
        Path node = nodeFolder(true);
        // Taken before the build, so a file saved while it runs counts as newer.
        Instant begin = Instant.now();

        say("Building the portal (1 of 3)");
        Path installed = FRONTEND.resolve("node_modules/.package-lock.json");
        Path wanted = FRONTEND.resolve("package-lock.json");
        if (!Files.exists(installed)
                || Files.getLastModifiedTime(installed).compareTo(Files.getLastModifiedTime(wanted)) < 0) {
            mustWork(FRONTEND, node, shell("npm", "ci", "--no-audit", "--no-fund"), "Installing the portal's packages failed.");
        }
        mustWork(FRONTEND, node, shell("npm", "run", "build"), "Building the portal failed.");

        say("Building the services with Maven (2 of 3). The first time downloads libraries, which can take 5 minutes");
        maven("Building the services failed.", "-DskipTests", "package");

        say("Putting the parts together (3 of 3)");
        assemble();
        Files.writeString(BUILT, "");
        Files.setLastModifiedTime(BUILT, FileTime.from(begin));
    }

    /** Unpacks the business services as infra/docker/local-services.Dockerfile does: their libraries go in one folder. */
    static void assemble() throws Exception {
        deleteTree(APP);
        Path lib = Files.createDirectories(APP.resolve("lib"));
        Path services = Files.createDirectories(APP.resolve("services"));
        for (String service : SERVICES.keySet()) {
            if (service.equals("api-gateway")) {
                continue;
            }
            Path unpacked = APP.resolve("unpacked");
            mustWork(ROOT, List.of(javaTool("java"), "-Djarmode=tools", "-jar",
                    ROOT.resolve(service).resolve("target/app.jar").toString(), "extract",
                    "--destination", unpacked.toString()), "Unpacking " + service + " failed.");
            Files.move(unpacked.resolve("app.jar"), services.resolve(service + ".jar"));
            try (Stream<Path> files = Files.list(unpacked.resolve("lib"))) {
                for (Path file : files.toList()) {
                    moveLibrary(file, lib.resolve(file.getFileName()));
                }
            }
            deleteTree(unpacked);
        }
        Files.copy(ROOT.resolve("local-services/target/launcher.jar"), APP.resolve("launcher.jar"));
        for (String program : List.of("discovery-server", "api-gateway")) {
            Files.copy(ROOT.resolve(program).resolve("target/app.jar"), APP.resolve(program + ".jar"));
        }
        Path dist = FRONTEND.resolve("dist");
        try (Stream<Path> files = Files.walk(dist)) {
            for (Path file : files.toList()) {
                Path copy = APP.resolve("portal").resolve(dist.relativize(file).toString());
                if (Files.isDirectory(file)) {
                    Files.createDirectories(copy);
                } else {
                    Files.copy(file, copy);
                }
            }
        }
    }

    private static void moveLibrary(Path source, Path target) throws IOException, InterruptedException {
        for (int attempt = 0; ; attempt++) {
            try {
                Files.move(source, target, StandardCopyOption.REPLACE_EXISTING);
                return;
            } catch (FileSystemException ex) {
                if (!WINDOWS || attempt == 9) {
                    throw ex;
                }
                // Windows scanners can briefly hold a newly extracted library open.
                Thread.sleep(500);
            }
        }
    }

    // ---------- helpers ----------

    static void say(String message) {
        System.out.println("\n==> " + message);
    }

    /** A program of the Java that runs this script, so the PATH does not matter. */
    static String javaTool(String name) {
        return Path.of(System.getProperty("java.home"), "bin", name + (WINDOWS ? ".exe" : "")).toString();
    }

    /** npm and the Maven wrapper are .cmd files on Windows, which only the Command Prompt can start. */
    static List<String> shell(String... command) {
        List<String> all = new ArrayList<>(WINDOWS ? List.of("cmd", "/c") : List.of());
        all.addAll(List.of(command));
        return all;
    }

    static int run(Path folder, List<String> command) throws Exception {
        return run(folder, null, command);
    }

    static int run(Path folder, Path firstOnPath, List<String> command) throws Exception {
        ProcessBuilder builder = new ProcessBuilder(command).directory(folder.toFile()).inheritIO();
        Map<String, String> environment = builder.environment();
        // Maven uses JAVA_HOME, which may point to an older Java than the one running this.
        environment.put("JAVA_HOME", System.getProperty("java.home"));
        // Maven and npm, the only programs started through shell().
        if (WINDOWS && command.get(0).equals("cmd")) {
            trustWindowsCertificates(environment);
        }
        if (firstOnPath != null) {
            // Windows calls it "Path", and this map would accept both names.
            String path = environment.keySet().stream().filter("PATH"::equalsIgnoreCase).findFirst().orElse("PATH");
            environment.put(path, firstOnPath + File.pathSeparator + environment.getOrDefault(path, ""));
        }
        return builder.start().waitFor();
    }

    static void mustWork(Path folder, List<String> command, String problem) throws Exception {
        mustWork(folder, null, command, problem);
    }

    static void mustWork(Path folder, Path firstOnPath, List<String> command, String problem) throws Exception {
        if (run(folder, firstOnPath, command) != 0) {
            throw new Problem(problem + " The first error above says why.\nIf it is about a download, check the "
                    + "internet connection (VPN, proxy) and run the same command again: finished downloads are kept.");
        }
    }

    static void mustBeStopped(String action) {
        if (PROGRAMS.stream().anyMatch(RunLocal::isRunning)) {
            throw new Problem("Stop the system before " + action + ": " + SCRIPT + " stop");
        }
    }

    /** False for a MySQL or Kafka that the person runs themselves. */
    static boolean isOurs(String program) {
        return !(program.equals("mysql") && OWN_MYSQL != null || program.equals("kafka") && OWN_KAFKA != null);
    }

    static boolean isRunning(String program) {
        return running(program).isPresent();
    }

    /** The process this script started, if it still runs. Its start time tells it from a later one with its number. */
    static Optional<ProcessHandle> running(String program) {
        try {
            String[] saved = Files.readString(processFile(program)).split("\n", -1);
            return ProcessHandle.of(Long.parseLong(saved[0].trim())).filter(ProcessHandle::isAlive)
                    .filter(process -> startTime(process).equals(saved[1].trim()));
        } catch (IOException neverStarted) {
            return Optional.empty();
        }
    }

    static String startTime(ProcessHandle process) {
        return process.info().startInstant().map(Instant::toString).orElse("");
    }

    static Path processFile(String program) {
        return PROCESSES.resolve(program);
    }

    static Path commandFile(String program) {
        return PROCESSES.resolve(program + ".command");
    }

    static Path log(String program) {
        return LOGS.resolve(program + ".log");
    }

    static String slashes(Path path) {
        return path.toString().replace('\\', '/');
    }

    static void portsMustBeFree() {
        List<Integer> ports = new ArrayList<>(SERVICES.values());
        ports.addAll(List.of(PORTAL_PORT, DISCOVERY_PORT));
        if (OWN_MYSQL == null) {
            ports.add(MYSQL_PORT);
        }
        if (OWN_KAFKA == null) {
            ports.addAll(List.of(KAFKA_PORT, KAFKA_CONTROLLER_PORT));
        }
        List<String> taken = ports.stream().filter(RunLocal::answers).map(String::valueOf).toList();
        if (!taken.isEmpty()) {
            throw new Problem("Another program already uses port " + String.join(", ", taken) + ".\nIf that is FD-AML in "
                    + "Docker, stop it with " + (WINDOWS ? ".\\run.cmd" : "./run.sh") + " down. Otherwise find the program with\n    "
                    + (WINDOWS ? "netstat -ano | findstr :" : "lsof -nP -iTCP:") + taken.get(0)
                    + (WINDOWS ? "\nThe last number is its process ID, as shown in Task Manager > Details." : ""));
        }
    }

    static boolean answers(int port) {
        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress(InetAddress.getLoopbackAddress(), port), 500);
            return true;
        } catch (IOException e) {
            return false;
        }
    }

    static boolean healthy(int port) {
        try {
            var connection = (HttpURLConnection) URI.create("http://127.0.0.1:" + port + "/actuator/health").toURL()
                    .openConnection(Proxy.NO_PROXY);
            connection.setConnectTimeout(500);
            connection.setReadTimeout(5_000);
            return connection.getResponseCode() == 200;
        } catch (IOException e) {
            return false;
        }
    }

    /** The gateway answers 503 until it has the services' addresses from Eureka. */
    static boolean gatewayFindsServices() throws IOException {
        var connection = (HttpURLConnection) URI.create("http://127.0.0.1:" + SERVICES.get("api-gateway")
                + "/api/v1/auth/login").toURL().openConnection(Proxy.NO_PROXY);
        connection.setConnectTimeout(500);
        connection.setReadTimeout(5_000);
        connection.setRequestMethod("POST");
        try {
            return connection.getResponseCode() < 500;
        } catch (IOException e) {
            return false;
        }
    }

    static List<String> lastLogLines(String program, int count) throws IOException {
        List<String> lines = new String(Files.readAllBytes(log(program)), StandardCharsets.UTF_8).lines().toList();
        return lines.subList(Math.max(0, lines.size() - count), lines.size());
    }

    static void deleteTree(Path folder) throws IOException {
        if (!Files.exists(folder)) {
            return;
        }
        Files.walkFileTree(folder, new SimpleFileVisitor<>() {
            @Override
            public FileVisitResult visitFile(Path file, BasicFileAttributes attributes) throws IOException {
                Files.delete(file);
                return FileVisitResult.CONTINUE;
            }

            @Override
            public FileVisitResult postVisitDirectory(Path dir, IOException e) throws IOException {
                Files.delete(dir);
                return FileVisitResult.CONTINUE;
            }
        });
    }
}
