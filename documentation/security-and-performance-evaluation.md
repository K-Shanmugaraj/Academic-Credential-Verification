# Security Testing & Performance Evaluation Report (Phase 7)

## 1. Testing Environment & Methodology

- **OS & Runtime:** Windows 11 (`amd64`), Java `21.0.13.1` (Eclipse Adoptium), Spring Boot `3.5.16`
- **Database Engine (Test Profile):** H2 `2.3.232` in-memory (`MODE=MySQL`)
- **Cryptography:** Java 21 JCA `Ed25519` (`EdDSA`), `SHA-256`, `AES/GCM/NoPadding` (256-bit), `BCrypt` (cost 12)
- **Sample Size:** `N = 20` sequential operations per metric after 1 warm-up issuance; concurrency measured with `1`, `5`, and `10` threads (`10`, `20`, `30` tasks respectively).
- **Limitations:** Benchmarks were executed against an in-memory H2 database on a single developer workstation without network latency or disk I/O contention from a remote MySQL 8.0 server. Production cloud latencies will include network RTT and MySQL disk flush overhead.

## 2. Security Test Coverage

| Test Suite | Scope Verified | Result |
| :--- | :--- | :--- |
| `AuthIntegrationTest` | JWT issuance, BCrypt hashing, duplicate email `409`, restricted role blocking `403`, invalid/expired JWT `401` | Passed (6/6) |
| `AdminIntegrationTest` | `ROLE_ADMIN` enforcement, institution approval/rejection, user suspension, audit logs | Passed (5/5) |
| `CredentialIssuanceIntegrationTest` | Approved-only issuance, AES-256-GCM encrypted DB storage, cross-student `403` isolation | Passed (2/2) |
| `DisclosureIntegrationTest` | SD-JWT selective disclosure, undisclosed claim omission, consent rejection/expiry, tampered JWT detection | Passed (3/3) |
| `RevocationIntegrationTest` | Issuer-only revocation, mandatory reason, invalidation of prior presentations, blocked new requests | Passed (1/1) |
| `ShareLinkIntegrationTest` | Unpredictable QR/share tokens, no claim/key leakage, expiry & revocation enforcement, CGPA omission | Passed (2/2) |
| `SecurityAndValidationTest` | SQL injection payloads in login/search/share-token, malformed JSON, invalid enum parameters | Passed (2/2) |

## 3. Measured Performance Results

### 3.1 Operation Latency (`N = 20`, milliseconds)

| Operation | Average (ms) | Min (ms) | Max (ms) |
| :--- | ---: | ---: | ---: |
| Credential Issuance (Ed25519 + SD-JWT + AES-GCM) | 35.90 | 20.88 | 56.71 |
| Credential Verification (Decrypt + Ed25519 + SHA-256) | 13.27 | 9.36 | 29.60 |
| Selective Disclosure Approval (Build SD-JWT + Encrypt) | 19.55 | 13.18 | 52.74 |
| Selective Disclosure Verification (Ed25519 + Digest Match) | 15.08 | 10.42 | 22.52 |
| QR / Share-Link Resolution | 9.02 | 5.08 | 14.84 |

### 3.2 Storage & Communication Overhead

| Artifact | Size (bytes) | Notes |
| :--- | ---: | :--- |
| Full SD-JWT (7 claims, plaintext) | 1,292 | Issuer-signed JWT + 7 salted disclosures |
| Encrypted DB Payload (`encrypted_sd_jwt`) | 1,760 | AES-256-GCM (12B IV + ciphertext + Base64) |
| Selective Presentation (2 claims: Degree, Grad Year) | 935 | 27.6% smaller than full SD-JWT; 5 claims hidden |

### 3.3 Concurrent Verification Latency

| Concurrent Threads | Total Tasks | Average Latency (ms) |
| ---: | ---: | ---: |
| 1 | 10 | 17.25 |
| 5 | 20 | 16.79 |
| 10 | 30 | 22.86 |
