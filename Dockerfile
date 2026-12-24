# PayLink application. The same image runs the API, the notification worker and the reconciliation worker.
FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /build
COPY pom.xml .
COPY src src
# The cache keeps the downloaded libraries between builds.
# Tests need a database, so the pipeline runs them before it builds this image.
RUN --mount=type=cache,target=/root/.m2 mvn -q -B package -Dmaven.test.skip=true

FROM eclipse-temurin:17-jre
WORKDIR /app
RUN useradd --system --no-create-home paylink
COPY --from=build /build/target/paylink.jar app.jar
USER paylink
EXPOSE 8080
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "app.jar"]
