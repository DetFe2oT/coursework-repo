FROM maven:3.9-eclipse-temurin-25 AS build
WORKDIR /workspace
COPY pom.xml .
COPY tournament-service/ tournament-service/
COPY bracket-service/ bracket-service/
RUN --mount=type=cache,target=/root/.m2,sharing=locked mvn -B -ntp -DskipTests package

FROM eclipse-temurin:25-jre-alpine AS runtime
WORKDIR /app
USER 10001:10001
ENTRYPOINT ["java", "-jar", "app.jar"]

FROM runtime AS tournament-service
COPY --from=build /workspace/tournament-service/target/*.jar app.jar
EXPOSE 8080

FROM runtime AS bracket-service
COPY --from=build /workspace/bracket-service/target/*.jar app.jar
EXPOSE 8081
