# syntax=docker/dockerfile:1
#
# One Dockerfile for every Spring Boot service. Compose picks the service with a build argument:
#
#   docker build -f services/Dockerfile --build-arg SERVICE=user-service -t foodsphere/user-service .
#
# The build context is the repository root, because a module's pom.xml needs the root pom.xml
# (its parent) and Maven needs every module's pom.xml to read the reactor.

# ---------------------------------------------------------------------------------------------
# Stage 1: build the jar with the Maven wrapper on JDK 25.
# ---------------------------------------------------------------------------------------------
FROM eclipse-temurin:25-jdk AS build
WORKDIR /workspace

# Build files first: these layers stay cached until a pom.xml changes.
COPY mvnw pom.xml ./
COPY .mvn/ .mvn/
# Every module's pom.xml, not only the one being built: Maven reads the whole reactor from the
# root pom, and a missing module fails with "Child module ... does not exist" (ShopSphere lesson).
COPY services/discovery-service/pom.xml    services/discovery-service/
COPY services/api-gateway/pom.xml          services/api-gateway/
COPY services/user-service/pom.xml         services/user-service/
COPY services/restaurant-service/pom.xml   services/restaurant-service/
COPY services/cart-service/pom.xml         services/cart-service/
COPY services/order-service/pom.xml        services/order-service/
COPY services/payment-service/pom.xml      services/payment-service/
COPY services/search-service/pom.xml       services/search-service/
COPY services/notification-service/pom.xml services/notification-service/
COPY services/delivery-service/pom.xml     services/delivery-service/
COPY services/review-service/pom.xml       services/review-service/

ARG SERVICE
RUN test -n "$SERVICE" || (echo "Build argument SERVICE is required, e.g. --build-arg SERVICE=user-service" && exit 1)

# Only this service's source code, so a change in one service does not rebuild the others.
COPY services/${SERVICE}/src services/${SERVICE}/src

# The cache mount keeps downloaded libraries (and the wrapper's Maven) between builds.
# One shared id + sharing=locked: Compose builds the services in parallel, and parallel writers to
# one Maven repository fail with "Remote host terminated the handshake" (ShopSphere lesson).
# Tests are skipped here: CI runs them, and the image build stays fast.
RUN --mount=type=cache,id=maven-repo,target=/root/.m2,sharing=locked \
    chmod +x mvnw \
 && ./mvnw -B -ntp -pl services/${SERVICE} -am package -DskipTests \
 && cp services/${SERVICE}/target/${SERVICE}-*.jar /workspace/app.jar

# ---------------------------------------------------------------------------------------------
# Stage 2: a small runtime image (JRE only, no build tools or source code).
# ---------------------------------------------------------------------------------------------
FROM eclipse-temurin:25-jre

# curl is for the Compose healthcheck (the Temurin images ship without curl or wget).
# This layer has nothing service-specific, so all eleven images share it.
RUN apt-get update \
 && DEBIAN_FRONTEND=noninteractive apt-get install -y --no-install-recommends curl \
 && rm -rf /var/lib/apt/lists/*

# Run as an unprivileged user, not root.
RUN useradd --uid 10001 --no-create-home --shell /usr/sbin/nologin app
USER app
WORKDIR /app

COPY --from=build --chown=app /workspace/app.jar app.jar

# Use a share of the container's memory limit for the heap, rather than a fixed -Xmx.
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75 -XX:+ExitOnOutOfMemoryError"

ENTRYPOINT ["java", "-jar", "/app/app.jar"]
