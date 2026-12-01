FROM eclipse-temurin:21-jdk-jammy AS builder

WORKDIR /app

COPY gradlew ./
COPY gradle ./gradle
COPY build.gradle settings.gradle ./
RUN chmod +x gradlew

COPY src ./src
RUN ./gradlew bootJar --no-daemon -x test


FROM eclipse-temurin:21-jre-alpine

WORKDIR /app

RUN mkdir -p /app/data /app/input_files /app/config

COPY --from=builder /app/build/libs/*.jar /app/app.jar

EXPOSE 8081 9090

ENTRYPOINT ["java", "-jar", "/app/app.jar"]