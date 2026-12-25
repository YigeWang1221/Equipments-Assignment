# Lab Equipment & Course Workflow Platform

A full-stack lab equipment borrowing and course assignment workflow platform featuring 3-tier JWT RBAC with instant Redis token revocation, a transactional equipment borrowing state machine, direct-to-MinIO presigned media uploads (up to 320 MB) with Nginx HTTP Range video streaming, an asynchronous export pipeline (Excel / HTML-sanitized PDF + QR-code ZIP), real-time WebSocket (STOMP) updates, and an interactive React + TypeScript analytics dashboard.

---

## Architecture Overview

```mermaid
flowchart LR
    Client["React + TypeScript SPA<br/>(Recharts, STOMP, Direct Upload)"]
    Nginx["Nginx Reverse Proxy<br/>SPA / API / WS / HTTP Range"]
    API["Spring Boot Backend<br/>Spring Security + JWT + STOMP"]
    Worker["Async Export Worker Pool<br/>POI / Jsoup / iText / ZXing"]
    MySQL[("MySQL 8<br/>InnoDB + Atomic SQL")]
    Redis[("Redis 7<br/>Token Store, Locks, Cache")]
    MinIO[("MinIO Object Storage<br/>Videos, Images, Export ZIPs")]

    Client -->|"HTTPS / WS (STOMP)"| Nginx
    Client -.->|"Direct Presigned PUT (≤320MB)"| MinIO
    Nginx -->|"/api/*, /ws"| API
    Nginx -->|"/media/* (HTTP 206 Range)"| MinIO
    API --> MySQL
    API --> Redis
    API -->|"Presign & statObject"| MinIO
    API -->|"Dispatch @Async"| Worker
    Worker -->|"Upload Artifacts"| MinIO
    Worker -->|"STOMP Push"| API
```

---

## Key Features

### 1. Auth, Concurrency & Borrowing State Machine
- **3-Tier RBAC (`ADMIN` / `TEACHER` / `STUDENT`)**: Stateless Spring Security + HS256 JWT authentication backed by a pluggable `TokenStore` (`RedisTokenStore` by default, `InMemoryTokenStore` for local/test runs) supporting instant single-token logout and admin user-wide token revocation.
- **Transactional Borrowing State Machine**: Enforces explicit state transitions (`PENDING → APPROVED | REJECTED | CANCELLED | EXPIRED`, `APPROVED → RETURNED | OVERDUE`, `OVERDUE → RETURNED`) via atomic conditional SQL updates (`WHERE id = ? AND isReturned = ?` and `WHERE id = ? AND (number - used) >= ?`) inside `@Transactional` boundaries to prevent concurrent overselling.
- **Multi-Instance Safe Scheduling**: Scheduled expiration of stale pending requests and overdue borrow transitions are guarded by `RedisLockService` (`SET NX PX` + Lua compare-and-delete release).

### 2. Direct-to-Object Media Pipeline
- **Zero-Proxy Large Uploads (up to 320 MB)**: Replaces backend-proxied multipart uploads with a 3-step presigned workflow:
  1. Client requests a presigned `PUT` URL via `POST /api/v1/media/presign-upload` (validated by category, MIME type, extension, and 320 MB size limit).
  2. Browser uploads directly to MinIO via `PUT` with progress tracking, keeping Spring Boot worker threads free of heavy media I/O.
  3. Client invokes `POST /api/v1/media/complete`, which verifies the uploaded object via `MinioClient.statObject(...)`, updates the submission record, and broadcasts a `MEDIA_VERIFIED` STOMP event.
- **HTTP Range Video Streaming**: Nginx proxies `/media/*` directly to MinIO with `proxy_force_ranges on`, `proxy_buffering off`, and `Accept-Ranges: bytes` for seekable video playback (`206 Partial Content`).

### 3. Async Export Pipeline & Real-Time Push
- **Non-Blocking Export Workers**: Dedicated `ThreadPoolTaskExecutor` (`exportTaskExecutor`) offloads:
  - **Bulk Gradebook Excel Exports** (Apache POI `.xlsx`)
  - **HTML-Sanitized PDF & QR-Code ZIP Packaging** (CommonMark Markdown → Jsoup `Safelist.relaxed()` XSS sanitization → iText `HtmlConverter` PDF → ZXing QR code PNGs → ZIP)
- **MinIO Storage & STOMP Delivery**: Artifacts are uploaded to MinIO with presigned download URLs; job lifecycle updates (`QUEUED → PROCESSING → COMPLETED | FAILED`) and borrow/equipment changes are pushed in real time over WebSocket STOMP (`/topic/exports`, `/topic/borrows`, `/topic/equipment`, `/topic/media`).

### 4. Frontend SPA & Utilization Analytics
- **React 18 + TypeScript + Vite SPA** (`frontend/`):
  - Role-based routing (`ProtectedRoute`) for `ADMIN`, `TEACHER`, and `STUDENT` (with built-in offline Demo Mode for instant UI preview).
  - Interactive **Recharts** dashboards (equipment utilization bar chart, borrow state donut breakdown, 14-day lab activity area chart) with real-time STOMP state synchronization.
  - Equipment borrowing state machine console, split-pane Markdown/rich-text + 320 MB direct video assignment workflow, async export job queue, and admin RBAC/revocation console.

---

## Tech Stack

| Layer | Technologies |
| :--- | :--- |
| **Backend** | Java 17+, Spring Boot 2.7, Spring Security, JJWT, MyBatis-Plus, Spring WebSocket (STOMP), Spring Data Redis |
| **Data & Storage** | MySQL 8, Redis 7, MinIO (S3-compatible object storage) |
| **Document & Media** | Apache POI, CommonMark, Jsoup, iText `html2pdf`, ZXing, Nginx HTTP Range Proxy |
| **Frontend** | React 18, TypeScript, Vite 5, React Router 6, Recharts, `@stomp/stompjs`, Lucide Icons |
| **Infrastructure** | Docker, Docker Compose, Nginx |

---

## Project Structure

```text
.
├── Emb/                                # Spring Boot backend service
│   ├── src/main/java/com/example/emb/
│   │   ├── analytics/                  # Lab & equipment utilization metrics API
│   │   ├── borrow/                     # Borrowing state machine, controller & Redis-locked scheduler
│   │   ├── config/                     # SecurityConfig, RedisConfig, MinioConfig, WebConfig
│   │   ├── export/                     # Async export workers (Excel, sanitized PDF + QR ZIP)
│   │   ├── media/                      # MinIO presigned direct upload & metadata callback
│   │   ├── security/                   # JWT provider, filter, RBAC roles, pluggable TokenStore
│   │   └── websocket/                  # STOMP WebSocket config & RealtimeEventPublisher
│   ├── src/test/java/com/example/emb/  # JUnit 5 + Mockito unit test suites
│   └── Dockerfile
├── frontend/                           # React 18 + TypeScript + Recharts SPA
│   ├── src/
│   │   ├── components/                 # ProtectedRoute, Layout (STOMP indicator & toasts)
│   │   ├── context/                    # AuthContext (JWT + Demo Mode), RealtimeContext (STOMP)
│   │   ├── pages/                      # Dashboard, Equipment, Assignments, Exports, Admin, Login
│   │   └── services/                   # Typed API client & 3-step presigned upload client
│   └── Dockerfile
├── deploy/nginx/nginx.conf             # SPA, API, WebSocket & HTTP Range /media/ proxy config
├── docker-compose.yml                  # Full stack (MySQL, Redis, MinIO, Backend, Nginx)
└── mini/                               # Legacy Vue 3 admin frontend
```

---

## Quick Start

### Option 1: Full Stack with Docker Compose

```bash
# 1. Build the React frontend bundle
cd frontend && npm install && npm run build && cd ..

# 2. Start MySQL, Redis, MinIO, Spring Boot backend, and Nginx
docker compose up --build -d
```

- **Web App (Nginx)**: `http://localhost`
- **Backend API**: `http://localhost:8090`
- **MinIO Console**: `http://localhost:9001`

### Option 2: Local Development

**Backend (`Emb/`):**
```bash
cd Emb
# Requires MySQL (3306), Redis (6379), and MinIO (9000), or override via env vars
mvn spring-boot:run
```

**Frontend (`frontend/`):**
```bash
cd frontend
npm install
npm run dev
```
The Vite dev server runs at `http://localhost:5173` and proxies `/api`, `/zjgsEmb`, `/media`, and `/ws` to `http://localhost:8090`. You can also click **Demo Mode** on the login page to explore all roles without a running backend.

---

## Core API Endpoints

| Domain | Method & Path | Access | Description |
| :--- | :--- | :--- | :--- |
| **Auth** | `POST /api/v1/auth/login` | Public | Authenticate and issue JWT (stored in `TokenStore`) |
| **Auth** | `POST /api/v1/auth/logout` | Authenticated | Revoke current JWT immediately |
| **Auth** | `POST /api/v1/auth/revoke-user/{userId}` | `ADMIN` | Revoke all active tokens for a user |
| **Borrowing** | `POST /api/v1/borrows` | Authenticated | Submit equipment borrow request (`PENDING`) |
| **Borrowing** | `POST /api/v1/borrows/{id}/approve` | `TEACHER`, `ADMIN` | Atomically approve & reserve stock |
| **Borrowing** | `POST /api/v1/borrows/{id}/reject` | `TEACHER`, `ADMIN` | Reject pending borrow request |
| **Borrowing** | `POST /api/v1/borrows/{id}/return` | `TEACHER`, `ADMIN` | Mark returned & release stock atomically |
| **Media** | `POST /api/v1/media/presign-upload` | Authenticated | Generate MinIO presigned `PUT` URL (≤320 MB) |
| **Media** | `POST /api/v1/media/complete` | Authenticated | Verify object via `statObject` & persist metadata |
| **Exports** | `POST /api/v1/exports/grades/{classId}` | `TEACHER`, `ADMIN` | Queue async Excel gradebook export (`202`) |
| **Exports** | `POST /api/v1/exports/submissions/{workId}/zip` | `TEACHER`, `ADMIN` | Queue async sanitized PDF + QR ZIP export (`202`) |
| **Analytics** | `GET /api/v1/analytics/overview` | `TEACHER`, `ADMIN` | KPI summary & utilization metrics |
| **Analytics** | `GET /api/v1/analytics/equipment-utilization` | `TEACHER`, `ADMIN` | Per-equipment usage breakdown |
| **WebSocket** | `WS /ws` (STOMP) | Authenticated | Real-time topics: `/topic/borrows`, `/topic/equipment`, `/topic/exports`, `/topic/media` |

---

## Running Tests & Verification

```bash
# Backend unit tests (37 tests across 8 suites: JWT/TokenStore, BorrowStateMachine,
# BorrowScheduler, MediaUploadService, HtmlSanitizerAndPdfService, AsyncExportService,
# AnalyticsService, RedisLockService)
cd Emb && mvn test -Dtest='!EmbApplicationTests'

# Frontend TypeScript type-check & production bundle
cd frontend && npm run build
```

---

## Key Environment Variables

| Variable | Default | Description |
| :--- | :--- | :--- |
| `DB_URL` / `DB_USERNAME` / `DB_PASSWORD` | `jdbc:mysql://localhost:3306/emb` | MySQL connection settings |
| `REDIS_HOST` / `REDIS_PORT` / `REDIS_PASSWORD` | `localhost` / `6379` | Redis connection for token store, locks & cache |
| `AUTH_TOKEN_STORE` | `redis` | `redis` (default) or `memory` |
| `JWT_SECRET` / `JWT_EXPIRATION_SECONDS` | *(dev default)* / `86400` | HS256 signing key & token TTL |
| `MINIO_ENDPOINT` / `MINIO_ACCESS_KEY` / `MINIO_SECRET_KEY` | `http://localhost:9000/` | MinIO object storage credentials |
| `MEDIA_MAX_UPLOAD_BYTES` | `335544320` (320 MB) | Max presigned direct upload size |
| `CORS_ALLOWED_ORIGINS` | `http://localhost:5173,...` | Allowed frontend & WebSocket origins |

---

## License

MIT
