# syntax=docker/dockerfile:1

# -------- Build stage --------
FROM eclipse-temurin:21-jdk AS build
WORKDIR /app

# Копируем gradle wrapper и метаданные заранее для кеширования зависимостей
COPY gradlew /app/gradlew
COPY gradle /app/gradle
COPY build.gradle.kts settings.gradle.kts gradle.properties /app/
RUN chmod +x ./gradlew \
 && ./gradlew --no-daemon --version

# Подготовим пустые каталоги src, чтобы предварительно прогрузить зависимости (best-effort)
RUN mkdir -p src/main/kotlin src/main/resources src/test/kotlin src/test/resources \
 && ./gradlew --no-daemon dependencies || true

# Копируем исходники и собираем дистрибутив
COPY src /app/src
RUN ./gradlew --no-daemon clean installDist

# -------- Runtime stage --------
FROM eclipse-temurin:21-jre AS runtime
WORKDIR /opt/app

# Копируем собранное приложение (скрипты запуска и либы)
COPY --from=build /app/build/install/is-it-alive /opt/app

# Значения по умолчанию для переменных окружения (можно переопределить при запуске)
ENV CHECK_INTERVAL_SECONDS=30 \
    REQUEST_TIMEOUT_SECONDS=10 \
    SITES_FILE=/data/sites.json

# Директория для персистентных данных (отдайте volume на хост)
VOLUME ["/data"]

# Запуск приложения (скрипт Gradle Application Plugin)
ENTRYPOINT ["./bin/is-it-alive"]

