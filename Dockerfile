FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /app
COPY pom.xml .
RUN mvn -B -q dependency:go-offline
COPY src src
# the tests need Docker themselves (Testcontainers) and run in CI
RUN mvn -B -q package -DskipTests

FROM eclipse-temurin:17-jre-alpine
RUN adduser -S app
USER app
COPY --from=build /app/target/task-planner-*.jar /app.jar
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app.jar"]
