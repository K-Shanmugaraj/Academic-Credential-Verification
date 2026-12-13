# Privacy-Preserving and Secure Cloud-Based Academic Credential Verification System

## Abstract
This paper presents the design, implementation, and empirical evaluation of a privacy-preserving, cloud-based academic credential verification system. The platform combines **Ed25519** digital signatures, **RFC 9901 Selective Disclosure JWT (SD-JWT)** with salted **SHA-256** claim digests, **AES-256-GCM** authenticated encryption for external key custody and credential storage, and **stateless JWT + RBAC** access control. Unlike naive JSON field-filtering schemes, our system preserves issuer signature verifiability when students disclose only verifier-requested claims, enforces backend consent and expiry controls, supports issuer-driven credential revocation, and enables revocable QR-based sharing.

## 1. System Architecture
The system comprises a React/TypeScript/Vite frontend, a Spring Boot 3.5 (Java 21) REST backend, a MySQL 8.0 relational database, and an external encrypted filesystem keystore (`KEYSTORE_DIR`). Four roles are enforced via Spring Security: `ADMIN`, `INSTITUTION`, `STUDENT`, and `VERIFIER`.

## 2. Cryptographic & Selective Disclosure Design
1. **Key Custody:** Approved institutions receive an `Ed25519` keypair. PKCS#8 private keys are encrypted with `AES-256-GCM` using `KEYSTORE_MASTER_SECRET` and stored outside MySQL; X.509 public keys are stored in `institution_signing_keys`.
2. **Issuance (SD-JWT):** Each academic claim (`studentName`, `registrationNumber`, `degree`, `department`, `graduationYear`, `cgpa`, `issueDate`) is salted with 128-bit randomness and hashed with `SHA-256`. Shuffled digests are embedded in `_sd` and signed with `EdDSA` (`Ed25519`).
3. **Selective Presentation:** Upon student approval, only disclosures matching the verifier's requested claims are appended to the unchanged issuer-signed JWT. Undisclosed claims (e.g., `cgpa`) are never transmitted.
4. **Revocation & QR Sharing:** Institutions can revoke their own credentials with a mandatory reason; previously approved presentations fail verification immediately upon revocation. Students generate 192-bit random, revocable, expiring `share_links` encoded as QR codes without exposing private keys or claims.

## 3. Experimental Evaluation
Measured on Windows 11, Java `21.0.13.1`, H2 `2.3.232` (`MODE=MySQL`), `N = 20` iterations:
- **Credential Issuance:** `35.90 ms` avg (`20.88–56.71 ms`)
- **Credential Verification:** `13.27 ms` avg (`9.36–29.60 ms`)
- **Selective Disclosure Approval:** `19.55 ms` avg (`13.18–52.74 ms`)
- **Selective Disclosure Verification:** `15.08 ms` avg (`10.42–22.52 ms`)
- **QR/Share-Link Resolution:** `9.02 ms` avg (`5.08–14.84 ms`)
- **Payload Overhead:** Full 7-claim SD-JWT = `1,292 B`; 2-claim selective presentation = `935 B` (27.6% reduction).
- **Concurrency:** `17.25 ms` (1 thread), `16.79 ms` (5 threads), `22.86 ms` (10 threads).

## 4. Limitations & Future Work
- **No Zero-Knowledge Predicate Proofs:** SD-JWT reveals exact values of disclosed claims; range proofs (e.g., `CGPA >= 8.0` without revealing exact CGPA) require ZKP schemes such as BBS+ or zk-SNARKs in future work.
- **Single-Host Keystore:** Production multi-node deployments should replace local encrypted key files with a cloud KMS/HSM.
