# Privacy-Preserving and Secure Cloud-Based Academic Credential Verification System

Phase 1 full-stack foundation for a privacy-preserving, cryptographically verifiable academic credential platform.

## Technology Stack

- **Frontend:** React 19, TypeScript, Vite 6, Tailwind CSS v4, React Router, Axios, Lucide React
- **Backend:** Java 21, Spring Boot 3.5.x, Maven, Spring Web, Spring Data JPA, Spring Security, Bean Validation, MySQL Connector/J
- **Database:** MySQL 8.x
- **Planned Security & Cryptography (Upcoming Phases):** SHA-256, Ed25519 digital signatures, AES-256-GCM, BCrypt, JWT authentication

## Prerequisites

- **Java Development Kit (JDK):** Java 21 (`JAVA_HOME` pointing to JDK 21)
- **Apache Maven:** 3.9+ (using Java 21)
- **Node.js:** `v20.15.0` or higher (Vite 6 supports Node `^18.0.0 || ^20.0.0 || >=22.0.0`)
- **npm:** 10.x
- **MySQL:** 8.0+ (local MySQL Server 8.0 service or Docker Desktop with `docker compose`)
- **Git:** 2.30+

## Project Structure

```text
academic-credential-verification/
  backend/                  # Spring Boot 3.5 (Java 21) REST API
    src/main/java/com/acvs/
      config/               # Security and CORS configuration
      controller/           # REST controllers (/api/health)
      crypto/               # Reserved for SHA-256, Ed25519, AES-256-GCM
      dto/                  # Request/response records
      entity/               # Reserved for JPA entities
      exception/            # Global REST exception handler
      repository/           # Reserved for Spring Data JPA repositories
      security/             # Reserved for JWT & authentication components
      service/              # Business logic services
      util/                 # Shared helpers
    src/main/resources/
      application.yml       # Environment-driven configuration
  frontend/                 # React + TypeScript + Vite + Tailwind CSS
  documentation/            # Architecture and design documentation
    architecture.md
  docker-compose.yml        # Optional MySQL 8 container setup
  .env.example              # Environment variable template (no real secrets)
  .gitignore
  README.md
```

## Environment Setup

1. Create a `.env` file in the repository root from the template:

   ```powershell
   Copy-Item .env.example .env
   ```

2. Update `.env` with your local MySQL credentials, JWT secret, and provisioning secret (never commit `.env` to Git):
   - `DB_HOST`, `DB_PORT`, `DB_NAME`
   - `DB_USERNAME`, `DB_PASSWORD`
   - `JPA_DDL_AUTO=update` (creates/updates Phase 2 tables in MySQL automatically on startup)
   - `JWT_SECRET` (required, minimum 32 characters for HMAC-SHA256)
   - `PROVISIONING_SECRET` (required only when approving pending institution accounts)
   - `MYSQL_ROOT_PASSWORD` (required if starting MySQL via Docker)

3. Ensure your database exists (when using a local MySQL 8 installation):

   ```sql
   CREATE DATABASE IF NOT EXISTS acvs_db;
   CREATE USER IF NOT EXISTS 'acvs_user'@'localhost' IDENTIFIED BY '<your_password>';
   GRANT ALL PRIVILEGES ON acvs_db.* TO 'acvs_user'@'localhost';
   FLUSH PRIVILEGES;
   ```

   Or, if using Docker:

   ```powershell
   docker compose up -d
   ```

## Running the Application

### 1. Start the Backend (Spring Boot)

```powershell
cd backend
mvn spring-boot:run
```

The backend listens on `http://localhost:8080` by default.

Verify the health-check endpoint:

```powershell
Invoke-RestMethod http://localhost:8080/api/health
```

Expected response:

```json
{
  "status": "UP",
  "service": "academic-credential-verification",
  "message": "Academic Credential Verification backend is running",
  "javaVersion": "21.0.13.1",
  "timestamp": "2026-11-29T16:30:00Z"
}
```

### 2. Start the Frontend (Vite + React)

In a separate terminal:

```powershell
cd frontend
npm install
npm run dev
```

Open `http://localhost:5173` in your browser. The landing page displays the project title and live connection status from `GET /api/health`, along with Sign In and Registration flows.

### 3. Phase 2 Authentication Endpoints & Institution Approval

- `POST /api/auth/register` — Public registration for `STUDENT` or `VERIFIER` accounts (`201 Created`). Self-registration as `INSTITUTION` is blocked (`403 Forbidden`).
- `POST /api/auth/institution-requests` — Submits an `INSTITUTION` onboarding request (`202 Accepted`, status `PENDING_APPROVAL`, `trustedIssuer=false`).
- `POST /api/auth/login` — Authenticates active users and returns a Bearer JWT (`200 OK`).
- `GET /api/auth/me` — Returns the authenticated user's profile without password hashes (`200 OK`).
- `POST /api/provisioning/institutions/{userId}/approve` — Controlled approval endpoint requiring the `X-Provisioning-Secret` header matching `PROVISIONING_SECRET` in `.env`:
  ```powershell
  Invoke-RestMethod -Method Post `
    -Uri "http://localhost:8080/api/provisioning/institutions/1/approve" `
    -Headers @{ "X-Provisioning-Secret" = "<your_provisioning_secret>" }
  ```

### 4. Initial Admin Provisioning & Admin Dashboard

Public registration (`POST /api/auth/register`) strictly blocks `ADMIN` role assignment (`403 Forbidden`). Provision an initial `ROLE_ADMIN` account using either:

1. **Startup Bootstrap (`.env`):** Set `ADMIN_BOOTSTRAP_EMAIL` and `ADMIN_BOOTSTRAP_PASSWORD` (min 8 characters) in `.env` before starting the backend. When no `ADMIN` account exists yet, one initial administrator is created on startup.
2. **Controlled Provisioning API:**
   ```powershell
   Invoke-RestMethod -Method Post `
     -Uri "http://localhost:8080/api/provisioning/admins" `
     -Headers @{ "X-Provisioning-Secret" = "<your_provisioning_secret>" } `
     -ContentType "application/json" `
     -Body '{"fullName":"System Admin","email":"admin@acvs.edu","password":"<strong_password>"}'
   ```

Once provisioned, sign in at `http://localhost:5173/admin/login` (or `http://localhost:5173/login`) to access `/admin/dashboard`, `/admin/institutions`, `/admin/users`, and `/admin/audit-logs`.

## Build & Test Commands

- **Backend tests & build:**
  ```powershell
  cd backend
  mvn clean test package
  ```
- **Frontend type-check & production build:**
  ```powershell
  cd frontend
  npm run build
  ```
