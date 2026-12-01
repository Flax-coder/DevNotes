# 🚀 DevNotes

![Java](https://img.shields.io/badge/Java-21-red)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-4-brightgreen)
![Angular](https://img.shields.io/badge/Angular-21-red)
![MySQL](https://img.shields.io/badge/MySQL-8-blue)
![Flyway](https://img.shields.io/badge/Flyway-migrations-orange)
![License](https://img.shields.io/badge/License-MIT-yellow)

**A social network for developers**: publish technical articles in Markdown with syntax-highlighted code, follow other developers, get a personal feed, discover content through tags.

Full-stack project built with **Spring Boot** (REST API) and **Angular** (SPA).

---

## ✨ Features

**For everyone**
- Browse articles, tags and public profiles (`/u/{handle}`) without an account
- Search across titles, subtitles, authors, categories and tags
- Responsive UI with light / dark theme

**For registered users**
- Publish articles instantly, written in **Markdown** with a *Write / Preview* editor and highlighted code blocks
- Up to 5 **tags** per article, with autocomplete from existing tags
- **Follow** other developers and read a **personal feed** (your posts + people you follow)
- Like and comment (comments support a safe subset of Markdown)
- Public profile with bio, links (GitHub, LinkedIn, portfolio), followers / following
- Account settings: change handle, email or password (the last two require the current password), delete account

**Moderation and administration**
- Post-publication moderation: moderators can hide and restore articles
- Users can apply to become moderators; admins review the requests
- Admin panel for users, roles, categories and articles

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
  - Database schema versioned with **Flyway** (`V1` baseline → `V5` tags), Hibernate in `validate` mode
  - Server-side **pagination** with a stable page format; feed and home counts computed with **aggregate queries** instead of loading collections (no N+1)
- **Testing**: 114 backend tests (JUnit 5, Mockito, MockMvc, and integration tests on a real MySQL database that roll back after each test) and 14 frontend tests (Vitest)
- **Frontend**: standalone components, lazy-loaded routes, reusable form controls (`ControlValueAccessor`) for tags and the Markdown editor, session-expiry handling via an HTTP interceptor

---

## 🧩 Tech stack

| Layer | Technologies |
|---|---|
| Backend | Java 21, Spring Boot 4, Spring Security, Spring Data JPA (Hibernate), Flyway, JJWT |
| Frontend | Angular 21, TypeScript, RxJS, Bootstrap 5, marked, DOMPurify, highlight.js |
| Data | MySQL 8, MinIO (S3-compatible object storage for images) |
| Testing | JUnit 5, Mockito, MockMvc, Vitest |
| Tooling | Maven, npm, Docker Compose |

---

## 🏗️ Architecture

```mermaid
flowchart LR
    Browser["Angular SPA<br/>(localhost:4200)"] -- "REST + JWT" --> API["Spring Boot API<br/>(localhost:8080)"]
    API -- "JPA / Flyway" --> DB[("MySQL")]
    API -- "S3 API" --> S3[("MinIO<br/>images")]
    Browser -- "image URLs" --> S3
```

```text
devnotes-api/   Spring Boot backend: controllers → services → repositories, DTOs, Flyway migrations
devnotes-web/   Angular frontend: pages, shared components, services, guards, interceptor
screenshots/    Images used in this README
```

---

## ▶️ Running locally

**Prerequisites:** Java 21, Node.js 22, MySQL 8, Docker (for MinIO).

1. **Database** — create an empty schema; Flyway creates the tables on first start:
   ```sql
   CREATE DATABASE aulabchronicles;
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

Open **http://localhost:4200** and register an account. To make it an administrator:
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

## 🌿 Branches

- **`main`** — DevNotes as a social network for developers (this README)
- **`blog`** — the original version: a role-based blog with editorial review (writers, reviewers, admin)

---

## 🗺️ Roadmap

- Public deployment
- Admin tools for tags and moderation reports
- Notifications (new followers, likes, comments)

---

## 👤 Author

**Flavio Trettenero** — Full-Stack Developer · Java · Spring Boot · Angular

---

## 📄 License

[MIT](./LICENSE)
