# Multi-stage build: Maven + JDK 17, then a slim JRE runtime image.
FROM maven:3.9.9-eclipse-temurin-17 AS build
WORKDIR /app
COPY pom.xml .
COPY common/pom.xml common/
COPY tenant-service/pom.xml tenant-service/
RUN mvn -q -pl common,tenant-service -am dependency:go-offline -DskipTests || true
COPY common/src common/src
COPY tenant-service/src tenant-service/src
RUN mvn -q -pl common,tenant-service -am package -DskipTests

FROM eclipse-temurin:17-jre-alpine
WORKDIR /app
COPY --from=build /app/tenant-service/target/*.jar app.jar
EXPOSE 8080 8081 8082 8083 8084 8085
ENTRYPOINT ["java", "-jar", "app.jar"]
