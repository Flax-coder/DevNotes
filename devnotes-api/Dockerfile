# =====================================================================
# DevNotes API - immagine multi-stage
#   1) build:   JDK 21 + Maven wrapper -> jar
#   2) runtime: solo JRE 21 (immagine più piccola), utente non root
# Configurazione via variabili d'ambiente (DB_URL, JWT_SECRET, S3_..., vedi application.properties).
# =====================================================================

# ---------- 1) build ----------
FROM eclipse-temurin:21-jdk-alpine AS build
WORKDIR /workspace

# Prima solo i file di Maven: finché pom.xml non cambia, le dipendenze restano in cache.
COPY mvnw pom.xml ./
COPY .mvn .mvn
RUN chmod +x mvnw && ./mvnw -q -B dependency:go-offline

COPY src src
# I test girano a parte (hanno bisogno di MySQL): qui solo il pacchetto.
RUN ./mvnw -q -B package -DskipTests

# ---------- 2) runtime ----------
FROM eclipse-temurin:21-jre-alpine
WORKDIR /app

RUN addgroup -S devnotes && adduser -S devnotes -G devnotes
COPY --from=build /workspace/target/*.jar app.jar
USER devnotes

EXPOSE 8080

# Usa la memoria assegnata al container (limiti di Docker/Kubernetes), non quella dell'host.
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75"

ENTRYPOINT ["java", "-jar", "/app/app.jar"]
