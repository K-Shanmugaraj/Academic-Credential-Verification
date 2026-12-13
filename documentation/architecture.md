# System Architecture — Phase 1 Foundation

## 1. Overview

The **Privacy-Preserving and Secure Cloud-Based Academic Credential Verification System** is structured as a decoupled client-server web application with a React + TypeScript single-page frontend, a Spring Boot 3 (Java 21) REST API backend, and a MySQL 8 relational database.

Phase 1 establishes the runnable project skeleton, environment-driven database connectivity, baseline security/CORS boundaries, and live frontend-to-backend health verification without prematurely implementing authentication, credential issuance, blockchain, or Zero-Knowledge Proofs.

## 2. High-Level Component Architecture

```text
+-----------------------------------+       HTTP/JSON (CORS)       +----------------------------------------+
|  Frontend (React + TypeScript)    | -------------------------->  |  Backend (Spring Boot 3.5 / Java 21)   |
|  - Vite 6 + Tailwind CSS v4       |   GET /api/health            |  - Spring Security (Stateless)         |
|  - React Router + Axios           | <--------------------------  |  - REST Controllers & Global Errors    |
|  - Port: 5173                     |                              |  - Service & Crypto/Security Layers    |
+-----------------------------------+                              +----------------------------------------+
                                                                                       |
                                                                                       | JDBC (HikariCP)
                                                                                       v
                                                                   +----------------------------------------+
                                                                   |  Database (MySQL 8.x)                  |
                                                                   |  - Configured strictly via env vars    |
                                                                   |  - Port: 3306                          |
                                                                   +----------------------------------------+
```

## 3. Backend Package Architecture (`com.acvs`)

- **`config`**: Cross-cutting configuration (`CorsConfig` for local frontend origin `http://localhost:5173`, `SecurityConfig` for stateless HTTP security permitting `/api/health`).
- **`controller`**: REST API endpoints (`HealthController` exposing `GET /api/health`).
- **`service`**: Application business services (`HealthService`).
- **`dto`**: Immutable Java 21 `record` payloads (`HealthResponse`, `ErrorResponse`).
- **`exception`**: Centralized exception translation (`GlobalExceptionHandler` via `@RestControllerAdvice`).
- **`repository`**: Reserved for Spring Data JPA repositories.
- **`entity`**: Reserved for JPA domain entities (users, institutions, credentials, verification logs).
- **`security`**: Reserved for JWT token provider, filter chain integration, and BCrypt password encoding.
- **`crypto`**: Reserved for cryptographic services (SHA-256 canonical hashing, Ed25519 asymmetric signing/verification, AES-256-GCM payload encryption).
- **`util`**: Reserved for shared validation and encoding utilities.

## 4. Frontend Architecture (`frontend/src`)

- **`services/api.ts`**: Centralized Axios HTTP client configured via `VITE_API_BASE_URL` (defaulting to `http://localhost:8080/api`).
- **`types/health.ts`**: Typed API contracts aligned with backend DTOs.
- **`pages/LandingPage.tsx`**: Initial landing view displaying the project title, Phase 1 architectural summary, and live backend connection status indicator.
- **`App.tsx`**: Client-side routing via `react-router-dom`.

## 5. Configuration & Secret Management

- All sensitive settings (database username, database password, and future JWT/signing keys) are externalized to environment variables and loaded via `spring.config.import` (`optional:file:.env[.properties]`).
- `.env.example` documents required keys with placeholder values only; `.env` is excluded via `.gitignore`.

## 6. Planned Phase Roadmap

1. **Phase 1 (Current):** Project foundation, environment configuration, CORS/security baseline, MySQL readiness, `/api/health`, and frontend status indicator.
2. **Phase 2:** Domain entities, MySQL schema migrations, user registration/login with BCrypt and JWT authentication, and role-based access control.
3. **Phase 3:** Cryptographic core (SHA-256 document/claim hashing, Ed25519 issuer key management & signatures, AES-256-GCM encrypted storage).
4. **Phase 4:** Privacy-preserving selective disclosure verification workflows, verifier portal, audit logging, and Swagger/OpenAPI documentation.
