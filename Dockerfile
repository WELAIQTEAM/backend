# syntax=docker/dockerfile:1
FROM eclipse-temurin:21-jdk@sha256:0a3f329821dcadf54b2a3033a15e2e9f007069a9db43d7f51897e6b80e726b07 AS build
WORKDIR /workspace
COPY gradlew settings.gradle.kts build.gradle.kts ./
COPY gradle ./gradle
RUN --mount=type=cache,id=fitai-gradle-wrapper,target=/root/.gradle/wrapper,sharing=locked \
    chmod +x gradlew && ./gradlew --no-daemon --version
COPY src ./src
RUN --mount=type=cache,id=fitai-gradle-wrapper,target=/root/.gradle/wrapper,sharing=locked \
    --mount=type=cache,id=fitai-gradle-caches,target=/root/.gradle/caches,sharing=locked \
    ./gradlew --no-daemon bootJar && cp build/libs/*-SNAPSHOT.jar /workspace/app.jar

FROM eclipse-temurin:21-jre@sha256:18bb4a91a3dea3f03ee31d3755af34dfb40f904fc77ab56cdc2f092e32fff9c2 AS runtime
WORKDIR /app
COPY --from=build /workspace/app.jar /app/app.jar
USER 10001:10001
EXPOSE 8000
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
