# =====================================================================
# DevNotes API - immagine multi-stage
#   1) build:   JDK 21 + Maven wrapper -> jar
#   2) runtime: solo JRE 21 (immagine più piccola), utente non root
# Configurazione via variabili d'ambiente (DB_URL, JWT_SECRET, S3_..., vedi application.properties).
# =====================================================================

# ---------- 1) build ----------
FROM eclipse-temurin:25-jdk-alpine AS build
WORKDIR /workspace

# Prima solo i file di Maven: finché pom.xml non cambia, le dipendenze restano in cache.
COPY mvnw pom.xml ./
COPY .mvn .mvn
RUN chmod +x mvnw && ./mvnw -q -B dependency:go-offline

COPY src src
# I test girano a parte (hanno bisogno di MySQL): qui solo il pacchetto.
RUN ./mvnw -q -B package -DskipTests

# ---------- 2) runtime ----------
FROM eclipse-temurin:25-jre-alpine
WORKDIR /app

# UID/GID numerici: Kubernetes (runAsNonRoot) può verificare che non sia root solo con un numero
RUN addgroup -S -g 10001 devnotes && adduser -S -u 10001 -G devnotes devnotes
COPY --from=build /workspace/target/*.jar app.jar
USER 10001:10001

EXPOSE 8080

# Usa la memoria assegnata al container (limiti di Docker/Kubernetes), non quella dell'host.
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75"

ENTRYPOINT ["java", "-jar", "/app/app.jar"]
