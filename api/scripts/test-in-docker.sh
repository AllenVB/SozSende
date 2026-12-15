#!/usr/bin/env bash
# Runs `mvn verify` inside a Maven container (no local Maven/JDK needed).
# Testcontainers reaches the host Docker daemon through the mounted socket.
set -euo pipefail
cd "$(dirname "$0")/.."
MSYS_NO_PATHCONV=1 docker run --rm \
  -v "$(pwd)":/src -w /src \
  -v /var/run/docker.sock:/var/run/docker.sock \
  -v prova-m2:/root/.m2 \
  -e TESTCONTAINERS_HOST_OVERRIDE=host.docker.internal \
  --add-host=host.docker.internal:host-gateway \
  maven:3.9-eclipse-temurin-21 mvn -B "${@:-verify}"
