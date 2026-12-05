# ── Stage 1: Build ───────────────────────────────────────────────────────────
FROM maven:3.9.6-eclipse-temurin-21 AS builder
WORKDIR /app
COPY pom.xml .
# Download dependencies first (cache layer)
RUN mvn dependency:go-offline -q
COPY src ./src
# Tests run in CI (.github/workflows/ci.yml); skipped here to keep image builds fast on free hosts
RUN mvn clean package -DskipTests -q

# ── Stage 2: Runtime ─────────────────────────────────────────────────────────
FROM eclipse-temurin:21-jre-alpine
WORKDIR /app

# Non-root user
RUN addgroup -S nestiq && adduser -S nestiq -G nestiq

COPY --from=builder /app/target/*.jar app.jar
RUN chown -R nestiq:nestiq /app
USER nestiq

EXPOSE 8080

# Container-aware sizing: uses 70% of the memory the host gives the container
# (works on a 512 MB free instance and on a big server alike).
ENV JAVA_OPTS="-XX:MaxRAMPercentage=70 -XX:+UseSerialGC -Xss512k"

ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar app.jar"]
