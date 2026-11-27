# Multi-stage build: Maven + JDK 17, then a slim JRE runtime image.
FROM maven:3.9.9-eclipse-temurin-17 AS build
WORKDIR /app
COPY pom.xml .
COPY common/pom.xml common/
COPY workflow-service/pom.xml workflow-service/
RUN mvn -q -pl common,workflow-service -am dependency:go-offline -DskipTests || true
COPY common/src common/src
COPY workflow-service/src workflow-service/src
RUN mvn -q -pl common,workflow-service -am package -DskipTests

FROM eclipse-temurin:17-jre-alpine
WORKDIR /app
COPY --from=build /app/workflow-service/target/*.jar app.jar
EXPOSE 8080 8081 8082 8083 8084 8085
ENTRYPOINT ["java", "-jar", "app.jar"]
