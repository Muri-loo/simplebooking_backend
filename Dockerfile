FROM eclipse-temurin:17-jdk AS build

WORKDIR /app

COPY gradlew settings.gradle.kts build.gradle.kts gradle.properties ./
COPY gradle ./gradle
COPY src ./src

ARG SKIP_TESTS=false
RUN chmod +x gradlew \
    && if [ "$SKIP_TESTS" = "true" ]; then \
        ./gradlew --no-daemon bootJar; \
    else \
        ./gradlew --no-daemon detekt test bootJar; \
    fi \
    && jar="$(find build/libs -maxdepth 1 -type f -name '*.jar' ! -name '*-plain.jar' -print -quit)" \
    && test -n "$jar" \
    && cp "$jar" /app/app.jar

FROM eclipse-temurin:17-jre

WORKDIR /app
COPY --from=build --chown=10001:10001 /app/app.jar ./app.jar

USER 10001:10001
EXPOSE 8080
ENV PORT=8080

ENTRYPOINT ["java", "-jar", "/app/app.jar"]
