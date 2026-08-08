# Multi-stage Spring Boot image (Java 21).
#
# SKIP_TESTS=true (default) skips unit/IT during image build for CI speed.
# Set SKIP_TESTS=false to run tests inside the build stage, e.g.:
#   docker build --build-arg SKIP_TESTS=false -t aja-api ./backend
#
# Runtime: non-root user, JAVA_OPTS for graceful shutdown / OOM exit.

ARG JAVA_IMAGE=eclipse-temurin:21-jdk-alpine
ARG JRE_IMAGE=eclipse-temurin:21-jre-alpine

FROM ${JAVA_IMAGE} AS deps
WORKDIR /workspace
RUN apk add --no-cache maven
COPY pom.xml .
# Download dependencies first for better layer caching
RUN mvn -B -q dependency:go-offline -DskipTests

FROM deps AS build
ARG SKIP_TESTS=true
WORKDIR /workspace
COPY src ./src
RUN if [ "$SKIP_TESTS" = "true" ]; then \
      mvn -B -q -DskipTests package; \
    else \
      mvn -B -q package; \
    fi

FROM ${JRE_IMAGE} AS runtime
WORKDIR /app

RUN apk add --no-cache curl wget \
  && addgroup -S app \
  && adduser -S app -G app

COPY --from=build /workspace/target/auto-job-apply-*.jar /app/app.jar
RUN chown -R app:app /app

USER app

ENV JAVA_OPTS="-XX:+ExitOnOutOfMemoryError -Dserver.shutdown=graceful"
EXPOSE 8080

HEALTHCHECK --interval=10s --timeout=5s --start-period=60s --retries=12 \
  CMD wget -qO- http://127.0.0.1:8080/actuator/health/readiness || curl -sf http://127.0.0.1:8080/actuator/health/readiness || exit 1

ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar /app/app.jar"]
