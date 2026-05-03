# ── Stage 1: Build ───────────────────────────────────────────────────────────
FROM gradle:8.5-jdk17 AS build

WORKDIR /app

# Cache dependency resolution separately from source compilation.
# Copy only the build scripts first so that a source-only change does not
# invalidate the dependency layer.
COPY build.gradle.kts settings.gradle.kts ./
RUN gradle dependencies --no-daemon || true

COPY src ./src
RUN gradle shadowJar --no-daemon

# ── Stage 2: Runtime ─────────────────────────────────────────────────────────
FROM eclipse-temurin:17-jre-alpine

WORKDIR /app

# curl  — needed to execute the test commands
# jq    — used by entrypoint.sh to validate the mounted JSON
RUN apk add --no-cache curl jq

# Application artefact
COPY --from=build /app/build/libs/test-runner.jar ./test-runner.jar

# Baked-in configuration (runner behaviour only — no test data)
COPY config/runner_config.json     /config/runner_config.json
COPY config/auth_request.curl      /config/auth_request.curl
COPY config/clearing_advice.curl   /config/clearing_advice.curl

# Entrypoint script
COPY docker/entrypoint.sh /entrypoint.sh
RUN chmod +x /entrypoint.sh

# Create the mount-point directories so they exist even without an explicit
# bind mount (an empty /data will be caught by the entrypoint validation).
RUN mkdir -p /data /results

# Declare volumes — documents intent and ensures /results persists when
# the operator provides a bind mount.
VOLUME ["/data", "/results"]

ENTRYPOINT ["/entrypoint.sh"]
