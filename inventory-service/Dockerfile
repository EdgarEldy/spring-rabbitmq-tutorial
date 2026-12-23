# Build stage: compiles common-lib then inventory-service with Maven, using the exact
# JDK the project targets. Built with the repo root as context (not this folder alone),
# since inventory-service depends on the common-lib module from the same reactor, not
# from a remote repository.
FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /workspace

# Copy the poms first so Maven's dependency cache layer only invalidates when
# dependencies change, not on every source edit.
COPY pom.xml .
COPY common-lib/pom.xml common-lib/pom.xml
COPY inventory-service/pom.xml inventory-service/pom.xml
RUN mvn -B -pl inventory-service -am dependency:go-offline

COPY common-lib/src common-lib/src
COPY inventory-service/src inventory-service/src
RUN mvn -B -pl inventory-service -am clean package -DskipTests

# Runtime stage: a JRE-only image, no Maven or build tools shipped to production.
FROM eclipse-temurin:17-jre-jammy AS runtime
WORKDIR /app

RUN useradd --system --create-home appuser \
    && mkdir -p /app/logs \
    && chown -R appuser:appuser /app
USER appuser

COPY --from=build --chown=appuser:appuser /workspace/inventory-service/target/inventory-service-*.jar app.jar

EXPOSE 8081
ENTRYPOINT ["java", "-jar", "app.jar"]
