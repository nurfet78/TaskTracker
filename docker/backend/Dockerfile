#syntax=docker/dockerfile:1

FROM eclipse-temurin:21-jdk AS build

WORKDIR /app

COPY .mvn .mvn
COPY mvnw pom.xml ./
RUN chmod +x mvnw

RUN --mount=type=cache,target=/root/.m2 ./mvnw -B dependency:go-offline
COPY src src
RUN --mount=type=cache,target=/root/.m2 ./mvnw -B clean package -DskipTests

FROM eclipse-temurin:21-jre

LABEL org.opencontainers.image.authors="Nuri"

WORKDIR /app

RUN apt-get update \
    && apt-get install -y --no-install-recommends curl \
    && rm -rf /var/lib/apt/lists \
    && useradd --system --uid 1001 --no-create-home app

COPY --from=build /app/target/*.jar app.jar

USER app

EXPOSE 8888

ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "app.jar"]