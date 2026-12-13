# Production Deployment Guide

## 1. Secrets & Environment Variables

Never deploy with default placeholders. Configure the following in your cloud secrets manager or `.env` (excluded from Git):

- `DB_USERNAME`, `DB_PASSWORD`, `MYSQL_ROOT_PASSWORD`
- `JWT_SECRET` (minimum 32 random bytes)
- `PROVISIONING_SECRET` (used once for initial admin/institution provisioning)
- `KEYSTORE_MASTER_SECRET` (minimum 32 random bytes, used for AES-256-GCM encryption of external Ed25519 private keys and stored SD-JWTs)
- `CORS_ALLOWED_ORIGINS` (exact HTTPS origin, e.g. `https://verify.university.edu`)

## 2. Production Startup (Docker Compose)

```powershell
docker compose -f docker-compose.prod.yml up -d --build
```

- **Health Check:** `GET /api/health`
- **External Keystore:** Mounted on named volume `keystore_prod_data` (`/app/keystore`), isolated from MySQL.
- **HTTPS / TLS:** Terminate TLS 1.2/1.3 at your cloud load balancer or reverse proxy (e.g., Nginx/Caddy/Cloudflare) forwarding `X-Forwarded-Proto: https` to the `frontend` container (`server.forward-headers-strategy: framework` is enabled in `application-prod.yml`).

## 3. Database Backups

Run [backup-mysql.ps1](file:///c:/Users/admin/OneDrive/Documents/academic-credential-verification/scripts/backup-mysql.ps1) on a scheduled task:

```powershell
.\scripts\backup-mysql.ps1 -DbName acvs_db -DbUser acvs_user
```
