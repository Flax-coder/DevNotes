# =====================================================================
# DevNotes Web - immagine multi-stage
#   1) build:   Node 22 -> build di produzione di Angular (file statici)
#   2) runtime: nginx serve i file e inoltra /api (backend) e /media (immagini su MinIO)
# =====================================================================

# ---------- 1) build ----------
FROM node:25-alpine AS build
WORKDIR /app

# Prima solo package*.json: finché non cambiano, "npm ci" resta in cache.
COPY package.json package-lock.json ./
RUN npm ci --no-audit --no-fund

COPY . .
RUN npx ng build --configuration production

# ---------- 2) runtime ----------
FROM nginx:1.27-alpine

# Indirizzi interni dei servizi: valori predefiniti per Docker Compose, sovrascrivibili.
ENV BACKEND_URL=http://backend:8080 \
    STORAGE_URL=http://minio:9000

# L'immagine ufficiale trasforma i file in /etc/nginx/templates/*.template in configurazione,
# sostituendo le variabili d'ambiente.
COPY nginx/default.conf.template /etc/nginx/templates/default.conf.template
COPY nginx/security-headers.conf /etc/nginx/snippets/security-headers.conf
COPY --from=build /app/dist/devnotes-web/browser /usr/share/nginx/html

EXPOSE 80
