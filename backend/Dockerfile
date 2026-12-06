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

# Uploaded files (audio, thumbnails) when APP_STORAGE_TYPE=local. Render's disk is
# wiped on every restart: there, set APP_STORAGE_TYPE=supabase (+ SUPABASE_URL,
# SUPABASE_SERVICE_ROLE_KEY) to keep them in Supabase Storage instead.
RUN mkdir -p /app/data/storage \
    && useradd --system --no-create-home vignette \
    && chown -R vignette /app
USER vignette

# Memory: Render's free instance has 512 MB for the whole container. The heap is
# only part of a JVM's footprint (metaspace for Spring/Hibernate classes, code
# cache, thread stacks), so everything is capped to stay well under the limit;
# above it Render kills the process without any Java error in the logs.
ENV APP_GLOTTOLOG_PYTHON=/opt/venv/bin/python \
    APP_STORAGE_ROOT=/app/data/storage \
    SPRING_PROFILES_ACTIVE=prod \
    SERVER_TOMCAT_THREADS_MAX=40 \
    SPRING_JMX_ENABLED=false \
    MALLOC_ARENA_MAX=2 \
    JAVA_OPTS="-Xmx200m -Xss512k -XX:MaxMetaspaceSize=160m -XX:ReservedCodeCacheSize=40m -XX:MaxDirectMemorySize=32m -XX:+UseSerialGC -XX:TieredStopAtLevel=1"

# Render injects PORT; application-prod.properties reads it (default 8081).
EXPOSE 8081
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar app.jar"]
