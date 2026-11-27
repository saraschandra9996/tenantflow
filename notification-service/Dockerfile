# Multi-stage build: Maven + JDK 17, then a slim JRE runtime image.
FROM maven:3.9.9-eclipse-temurin-17 AS build
WORKDIR /app
COPY pom.xml .
COPY common/pom.xml common/
COPY notification-service/pom.xml notification-service/
RUN mvn -q -pl common,notification-service -am dependency:go-offline -DskipTests || true
COPY common/src common/src
COPY notification-service/src notification-service/src
RUN mvn -q -pl common,notification-service -am package -DskipTests

FROM eclipse-temurin:17-jre-alpine
WORKDIR /app
COPY --from=build /app/notification-service/target/*.jar app.jar
EXPOSE 8080 8081 8082 8083 8084 8085
ENTRYPOINT ["java", "-jar", "app.jar"]
