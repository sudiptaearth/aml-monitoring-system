# One Dockerfile for every Spring Boot module. Build the jars first (mvn -DskipTests package),
# then Compose passes MODULE (for example alert-service) as a build argument.
FROM eclipse-temurin:21-jre-alpine

ARG MODULE
# Runs as an unprivileged user. Health checks use busybox wget, which the alpine base already has.
RUN addgroup -S app && adduser -S app -G app
WORKDIR /app
COPY ${MODULE}/target/app.jar /app/app.jar
USER app

ENV JAVA_OPTS="-XX:MaxRAMPercentage=75 -XX:+ExitOnOutOfMemoryError"
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar /app/app.jar"]
