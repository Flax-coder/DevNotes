# 🚀 DevNotes

[![CI](https://github.com/Flax-coder/DevNotes/actions/workflows/ci.yml/badge.svg)](https://github.com/Flax-coder/DevNotes/actions/workflows/ci.yml)
![Java](https://img.shields.io/badge/Java-21-red)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-4-brightgreen)
![Angular](https://img.shields.io/badge/Angular-21-red)
![MySQL](https://img.shields.io/badge/MySQL-8-blue)
![Flyway](https://img.shields.io/badge/Flyway-migrations-orange)
![Docker](https://img.shields.io/badge/Docker-Compose-2496ED)
![Kubernetes](https://img.shields.io/badge/Kubernetes-Kustomize-326CE5)
![License](https://img.shields.io/badge/License-MIT-yellow)

**A social network for developers**: publish technical articles in Markdown with syntax-highlighted code, follow other developers, get a personal feed, discover content through tags.

Full-stack project built with **Spring Boot** (REST API) and **Angular** (SPA).

---

## ✨ Features

**For everyone**
- Browse articles, tags and public profiles (`/u/{handle}`) without an account
- Search across titles, subtitles, authors and tags
- Responsive UI with light / dark theme

**For registered users**
- Publish notes instantly, each with a **note type** (💡 TIL, 🐛 bug fixed, 📘 guide, 🛠️ project, 💬 reflection), written in **Markdown** with a *Write / Preview* editor and highlighted code blocks
- Up to 5 **tags** per article, with autocomplete from existing tags
- **Follow** other developers and read a **personal feed** (your posts + people you follow)
- React to articles (❤️ 🔥 🤯 🙌 💡) and comment (comments support a safe subset of Markdown)
- Public profile with bio, links (GitHub, LinkedIn, portfolio), followers / following, and notes filterable by type
- Account settings: change handle, email or password (the last two require the current password), delete account

**Moderation and administration**
- Post-publication moderation: moderators can hide and restore articles
- Users can apply to become moderators; admins review the requests
- Admin panel for users, roles and articles

---

## 🧠 Engineering highlights

Things worth a look in the code:

- **Security**
  - Stateless JWT authentication, role-based authorization, ownership checks on every write (an article, its images, a comment can only be changed by their author or an admin)
  - Markdown rendered client-side through a **sanitizing pipeline** (`marked` → `DOMPurify` → Angular's own sanitizer): raw HTML is shown as text, `javascript:` URLs and `on*` attributes are stripped, covered by XSS tests
  - Public DTOs never expose private data (e.g. comments and profiles never contain emails)
  - Secrets kept out of the repository (`secrets.properties` / environment variables)
  - Uniform JSON error responses with correct HTTP status codes; internal details only in logs
- **Data**
  - Database schema versioned with **Flyway** (`V1` baseline → `V8` note types), Hibernate in `validate` mode
  - Server-side **pagination** with a stable page format; feed and home counts computed with **aggregate queries** instead of loading collections (no N+1)
- **Containers and Kubernetes**
  - Multi-stage Docker images running as non-root users; nginx serves the SPA and is the single entry point (`/api` → backend, `/media` → image storage), so no CORS is needed
  - Configuration entirely through environment variables; health, liveness and readiness probes via Spring Boot Actuator (readiness includes the database)
  - Kubernetes manifests with **Kustomize** (base + local overlay): MySQL and MinIO as StatefulSets with persistent volumes, 2 replicas of the stateless API with zero-downtime rolling updates, generated ConfigMap / Secret
  - A fresh environment works on first start: Flyway creates the schema, the API creates the storage bucket and the first admin (from environment variables), and concurrent replicas starting together are handled
- **Testing**: 130 backend tests (JUnit 5, Mockito, MockMvc, and integration tests on a real MySQL database that roll back after each test) and 14 frontend tests (Vitest)
- **Frontend**: standalone components, lazy-loaded routes, reusable form controls (`ControlValueAccessor`) for tags and the Markdown editor, session-expiry handling via an HTTP interceptor

---

## 🧩 Tech stack

| Layer | Technologies |
|---|---|
| Backend | Java 21, Spring Boot 4, Spring Security, Spring Data JPA (Hibernate), Flyway, JJWT |
| Frontend | Angular 21, TypeScript, RxJS, Bootstrap 5, marked, DOMPurify, highlight.js |
| Data | MySQL 8, MinIO (S3-compatible object storage for images) |
| Testing | JUnit 5, Mockito, MockMvc, Vitest |
| Infrastructure | Docker, Docker Compose, Kubernetes, Kustomize, nginx, Spring Boot Actuator |
| Tooling | Maven, npm |

---

## 🏗️ Architecture

In containers (Docker Compose or Kubernetes) everything is served from a single origin:

```mermaid
flowchart LR
    Browser -- "HTTP" --> Web["nginx<br/>Angular SPA"]
    Web -- "/api/*" --> API["Spring Boot API<br/>(2 replicas on Kubernetes)"]
    Web -- "/media/*" --> S3[("MinIO<br/>images")]
    API -- "JPA / Flyway" --> DB[("MySQL")]
    API -- "S3 API" --> S3
```

```text
devnotes-api/   Spring Boot backend: controllers → services → repositories, DTOs, Flyway migrations
devnotes-web/   Angular frontend: pages, shared components, services, guards, interceptor
k8s/            Kubernetes manifests: base/ (all resources) + overlays/local/ (Docker Desktop)
compose.yaml    The whole stack with Docker Compose
screenshots/    Images used in this README
```

---

## ▶️ Running locally

Three options, from the quickest to the one for development. The first two only need Docker.

### Option 1 — Docker Compose

```bash
docker compose up --build
```

Open **http://localhost:8100** and log in as `admin@devnotes.local` / `admin-devnotes`, or register a new account.
The default values are for local use only: copy `.env.example` to `.env` to change passwords, the JWT secret, the admin account or the ports.

### Option 2 — Kubernetes (Docker Desktop)

Enable Kubernetes in Docker Desktop, then:

```bash
docker compose build                       # builds devnotes-api:local and devnotes-web:local
kubectl apply -k k8s/overlays/local        # everything goes into the "devnotes" namespace
kubectl -n devnotes get pods               # wait until all pods are Running and 1/1
```

Open **http://localhost:8200** (same admin account as above).

```bash
# after changing the code: rebuild and restart the pods
docker compose build && kubectl -n devnotes rollout restart deploy/backend deploy/frontend

# MinIO console on http://localhost:9201 (devnotes / devnotes-minio-secret)
kubectl -n devnotes port-forward svc/minio 9201:9001

# remove everything, data included
kubectl delete -k k8s/overlays/local
```

The secrets in `k8s/overlays/local` are development values; a real environment would keep them out of the repository (e.g. Sealed Secrets or External Secrets).

### Option 3 — Development mode (hot reload)

**Prerequisites:** Java 21, Node.js 22, MySQL 8, Docker (for MinIO).

1. **Database** — create an empty schema; Flyway creates the tables on first start:
   ```sql
   CREATE DATABASE devnotes;
   ```
   The default connection is `root` / `root` on `localhost:3306`; override it with the `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` environment variables.

2. **Secrets** — copy the example file and fill it in (at least `JWT_SECRET`, 32+ random characters):
   ```bash
   cd devnotes-api
   cp secrets.properties.example secrets.properties
   ```

3. **Image storage (MinIO)**:
   ```bash
   cd devnotes-api
   docker compose up -d
   ```

4. **Backend** (port 8080):
   ```bash
   cd devnotes-api
   ./mvnw spring-boot:run
   ```

5. **Frontend** (port 4200):
   ```bash
   cd devnotes-web
   npm install
   npm start
   ```

Open **http://localhost:4200** and register an account. To create an administrator, start the backend once with the `ADMIN_EMAIL` and `ADMIN_PASSWORD` environment variables (an existing user with that email is promoted), or run:
```sql
INSERT INTO users_roles (user_id, role_id)
SELECT u.id, r.id FROM users u, roles r
WHERE u.email = 'you@example.com' AND r.name = 'ROLE_ADMIN';
```

### Tests

```bash
cd devnotes-api && ./mvnw test     # backend (needs the MySQL database above)
cd devnotes-web && npm test        # frontend
```

---

## 🚀 Deploy (production)

The same `compose.yaml`, plus `compose.prod.yaml` on top of it:

- **Caddy** in front of everything: automatic HTTPS (Let's Encrypt), HTTP → HTTPS redirect, HSTS. It is the only container reachable from the internet; nginx, the backend, MySQL and MinIO stay on Docker's internal network.
- **No default secrets**: if a required variable is missing, `docker compose` refuses to start and says which one.
- The backend connects with a **dedicated MySQL user** (not root); containers **restart automatically**; logs are **rotated** (about 30 MB per service).

On a server with Docker (e.g. a small VPS), with the domain's DNS already pointing to it:

```bash
git clone https://github.com/Flax-coder/DevNotes.git && cd DevNotes
cp .env.production.example .env.production   # fill in every value (secrets: openssl rand -base64 48)
docker compose -f compose.yaml -f compose.prod.yaml --env-file .env.production up -d --build
```

Updating to a new version: `git pull`, then the same `up -d --build` command. `.env.production` never goes into the repository.

### Backups

`scripts/backup.sh` dumps the database and archives the uploaded images, **encrypted with [age](https://github.com/FiloSottile/age)**: the server only holds the public key, so the backups can't be read even if the server is compromised. Backups are kept for 30 days (then deleted, also from the off-site copy), so deleted accounts disappear from backups too.

```bash
# once, on YOUR computer (not the server): the private key stays with you
age-keygen -o devnotes-backup.key            # prints "Public key: age1..."

# on the server
sudo apt install age rclone
sudo mkdir -p /var/backups/devnotes
echo "age1..." | sudo tee /var/backups/devnotes/age-recipient.txt
rclone config                                # optional: an off-site remote (Storage Box, B2, S3...)

# every night at 3:00 (crontab -e)
0 3 * * * cd /opt/DevNotes && RCLONE_REMOTE=remote:devnotes scripts/backup.sh >> /var/log/devnotes-backup.log 2>&1
```

Restore (overwrites the current data, asks for confirmation):

```bash
AGE_IDENTITY=~/devnotes-backup.key scripts/restore.sh 20261204T030000Z
```

After a restore, accounts deleted after the backup date are back and must be deleted again.

---

## 📸 Screenshots

### 🌞 Light mode

<p align="center">
  <img src="./screenshots/home.png" width="45%" />
  <img src="./screenshots/admin.png" width="45%" />
</p>

<p align="center">
  <img src="./screenshots/create.png" width="45%" />
  <img src="./screenshots/my-articles.png" width="45%" />
</p>

### 🌙 Dark mode

<p align="center">
  <img src="./screenshots/dhome.png" width="45%" />
  <img src="./screenshots/dadmin.png" width="45%" />
</p>

<p align="center">
  <img src="./screenshots/dcreate.png" width="45%" />
  <img src="./screenshots/dmy-articles.png" width="45%" />
</p>

---

## 📜 History

DevNotes started as the final project of a Java full-stack bootcamp: a role-based blog with editorial review. It was then rebuilt into a social platform for developers, adding security hardening, database migrations, tests, CI, containers and Kubernetes. The full history is in the commit log.

---

## 🗺️ Roadmap

- Public deployment (a managed Kubernetes cluster or a small VPS with the same images)
- Admin tools for tags and moderation reports
- Notifications (new followers, reactions, comments)

---

## 👤 Author

**Flavio Trettenero** — Full-Stack Developer · Java · Spring Boot · Angular

---

## 📄 License

[MIT](./LICENSE)
