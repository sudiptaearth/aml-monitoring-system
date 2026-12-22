import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.apache.kafka.clients.admin.Admin;
import org.apache.kafka.clients.admin.NewTopic;

/**
 * Creates the topics that do not exist yet, with the same settings as kafka-init in docker-compose.yml. RunLocal starts
 * it with Kafka's own libraries: one short Java process instead of one per topic with Kafka's command-line tools.
 */
public class CreateTopics {

    private static final List<String> TOPICS = List.of("fdaml.transactions.received.v1", "fdaml.monitoring.results.v1",
            "fdaml.alerts.created.v1", "fdaml.cases.status-changed.v1", "fdaml.audit.events.v1",
            "fdaml.transactions.monitored.v1");

    public static void main(String[] args) throws Exception {
        try (Admin admin = Admin.create(Map.of("bootstrap.servers", args[0], "default.api.timeout.ms", "60000"))) {
            Set<String> existing = admin.listTopics().names().get();
            Set<NewTopic> missing = TOPICS.stream().filter(name -> !existing.contains(name))
                    .map(name -> new NewTopic(name, 3, (short) 1)).collect(Collectors.toSet());
            admin.createTopics(missing).all().get();
        }
    }
}
