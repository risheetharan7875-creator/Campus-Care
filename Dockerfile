# CampusCare — dependency-free Java 17 server packaged as a small container.
# Build: docker build -t campuscare:local .
# The real API key is never baked into the image; deploy/entrypoint.sh writes
# config.txt at runtime from protected environment values.

FROM eclipse-temurin:17-jdk AS build
WORKDIR /src
COPY src ./src
RUN mkdir -p /out/build \
    && javac --release 17 -Xlint:all -encoding UTF-8 -d /out/build \
        $(find src/main/java -name '*.java' | sort)

FROM eclipse-temurin:17-jre
WORKDIR /app
COPY --from=build /out/build ./build
COPY frontend ./frontend
COPY deploy/entrypoint.sh /usr/local/bin/campuscare-entrypoint
RUN chmod 0755 /usr/local/bin/campuscare-entrypoint \
    && mkdir -p /app/data /app/reports

# 0.0.0.0 is opt-in deployment behaviour; local runs still default to loopback.
ENV BIND_HOST=0.0.0.0 \
    PORT=8080 \
    DATA_DIR=data \
    AI_ENDPOINT=https://generativelanguage.googleapis.com/v1beta/openai/chat/completions \
    AI_MODEL=gemini-3.5-flash-lite \
    REQUEST_TIMEOUT_MS=10000

VOLUME ["/app/data", "/app/reports"]
EXPOSE 8080
ENTRYPOINT ["/usr/local/bin/campuscare-entrypoint"]
