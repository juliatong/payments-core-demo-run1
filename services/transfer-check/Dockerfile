# Build from the repository root, so the tests can read the legacy golden master:
#   docker build -f services/transfer-check/Dockerfile .
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /src/services/transfer-check
COPY services/transfer-check/pom.xml .
RUN mvn -q -B dependency:go-offline
COPY legacy/fixtures/ /src/legacy/fixtures/
COPY services/transfer-check/src/ src/
RUN mvn -q -B package

FROM eclipse-temurin:21-jre
COPY --from=build /src/services/transfer-check/target/transfer-check.jar /app/transfer-check.jar
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/transfer-check.jar"]
