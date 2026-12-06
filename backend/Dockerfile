# Vignette API — image used by Render (Root Directory = backend).
#
#   docker build -t vignette-api backend
#   docker run -p 8081:8081 -e SPRING_PROFILES_ACTIVE=prod -e DB_URL=... vignette-api

# --- Stage 1: build the boot jar (target/projet-info.jar) --------------------------
FROM maven:3.9-eclipse-temurin-23 AS build
WORKDIR /build

# Dependencies first, so they stay cached while only the sources change.
COPY pom.xml .
RUN mvn -B -q dependency:go-offline

COPY src ./src
RUN mvn -B -q -DskipTests package

# --- Stage 2: run it on a JRE, with python3 for the Glottolog worker ---------------
FROM eclipse-temurin:23-jre
WORKDIR /app

# The worker runs as `python -m glottolog_worker` from ./scripts (see
# GlottologPythonBootstrapService); its deps go in a venv (Ubuntu forbids system pip).
RUN apt-get update \
    && apt-get install -y --no-install-recommends python3 python3-venv \
    && rm -rf /var/lib/apt/lists/*

COPY scripts/glottolog_worker/requirements.txt /tmp/requirements.txt
RUN python3 -m venv /opt/venv \
    && /opt/venv/bin/pip install --no-cache-dir -r /tmp/requirements.txt \
    && rm /tmp/requirements.txt

COPY scripts ./scripts
COPY --from=build /build/target/projet-info.jar ./app.jar

# Uploaded files (audio, thumbnails). Render's disk is wiped on each deploy:
# mount a Render Disk here, or point APP_STORAGE_ROOT elsewhere.
RUN mkdir -p /app/data/storage \
    && useradd --system --no-create-home vignette \
    && chown -R vignette /app
USER vignette

ENV APP_GLOTTOLOG_PYTHON=/opt/venv/bin/python \
    APP_STORAGE_ROOT=/app/data/storage \
    SPRING_PROFILES_ACTIVE=prod \
    JAVA_OPTS="-XX:MaxRAMPercentage=75"

# Render injects PORT; application-prod.properties reads it (default 8081).
EXPOSE 8081
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar app.jar"]
