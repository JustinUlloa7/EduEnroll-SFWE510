# --- Build stage ---
FROM maven:3.9-eclipse-temurin-25 AS build
WORKDIR /build
COPY pom.xml .
COPY src ./src
RUN mvn -B -q clean package -DskipTests

# --- Runtime stage ---
FROM eclipse-temurin:25-jre AS runtime
WORKDIR /app

RUN apt-get update \
    && apt-get install -y --no-install-recommends curl \
    && rm -rf /var/lib/apt/lists/*

RUN addgroup --system spring && adduser --system --ingroup spring spring
COPY --from=build /build/target/enrollment-service-*.jar app.jar
RUN chown spring:spring app.jar
USER spring

EXPOSE 8082

ENTRYPOINT ["java", "-jar", "/app/app.jar"]
