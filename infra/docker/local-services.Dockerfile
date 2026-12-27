# All business services in one JVM, to save memory on a laptop (see local-services/). Local use only.
FROM eclipse-temurin:21-jre-alpine AS unpack
WORKDIR /unpack
COPY . .
# Splits each service jar into its own code and its libraries. The services use the same library versions, so the
# libraries go into one shared folder.
RUN mkdir -p /app/lib /app/services && \
    mv local-services/target/launcher.jar /app/launcher.jar && \
    for s in identity-service customer-risk-service transaction-service monitoring-service alert-service \
             case-management-service compliance-reporting-service audit-service; do \
      java -Djarmode=tools -jar "$s/target/app.jar" extract --destination "/tmp/$s" && \
      mv "/tmp/$s/app.jar" "/app/services/$s.jar" && \
      cp "/tmp/$s"/lib/*.jar /app/lib/ && rm -rf "/tmp/$s" || exit 1; \
    done

FROM eclipse-temurin:21-jre-alpine
RUN addgroup -S app && adduser -S app -G app
WORKDIR /app
COPY --from=unpack /app /app
USER app
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -cp '/app/launcher.jar:/app/lib/*' com.fdaml.local.LocalServicesLauncher /app/services"]
