# Privacy-Preserving and Secure Cloud-Based Academic Credential Verification System

A secure web-based platform for issuing, managing, sharing, and verifying academic credentials while preserving student privacy through cryptographic security and selective disclosure.

## 📌 Overview

Academic credential verification is an important process in education and recruitment. Traditional verification methods often involve manual communication between educational institutions and organizations, making the process time-consuming and potentially exposing unnecessary student information.

The **Privacy-Preserving and Secure Cloud-Based Academic Credential Verification System (ACVS)** addresses these challenges through a secure digital platform.

The system enables authorized institutions to issue digitally signed academic credentials, allows students to manage their credentials and control information sharing, and provides verifiers with a mechanism to validate credential authenticity.

It combines digital signatures, encryption, role-based access control, and SD-JWT selective disclosure to provide secure and privacy-preserving academic credential verification.

## 🎯 Objectives

- Develop a secure platform for academic credential issuance and verification.
- Implement role-based authentication and authorization.
- Protect academic credentials using cryptographic techniques.
- Enable selective disclosure of academic information.
- Provide student-controlled consent for information sharing.
- Support credential verification and revocation.
- Maintain audit records for important system activities.

## ✨ Key Features

### 1. Role-Based Authentication
- Supports four user roles: Admin, Institution, Student, and Verifier.
- JWT-based stateless authentication.
- BCrypt password hashing.
- Role-based access restrictions.

### 2. Institution Management
- Institution registration.
- Administrator approval workflow.
- Access to credential issuance for approved institutions.

### 3. Secure Credential Issuance
- Academic credential creation.
- Unique credential ID generation.
- Ed25519 digital signatures.
- Secure credential storage.

### 4. Privacy-Preserving Selective Disclosure
- SD-JWT-based selective disclosure.
- SHA-256 disclosure digests.
- Sharing of only the required academic claims.
- Student-controlled disclosure approval.

### 5. Secure Credential Storage
- AES-256-GCM encryption for stored credential data.
- Private signing keys maintained outside the database.
- Configurable key storage location.

### 6. Credential Sharing and Verification
- QR-based sharing references.
- Secure, revocable share links.
- Digital signature verification.
- Credential status validation.

### 7. Credential Revocation and Auditing
- Credential revocation with a mandatory reason.
- Revoked credentials are rejected during verification.
- Audit records for important system activities.

## 👥 User Roles

| Role | Responsibilities |
|---|---|
| Admin | Manage users and review institution registration requests. |
| Institution | Register and issue academic credentials after approval. |
| Student | View credentials and manage disclosure requests. |
| Verifier | Request academic information and verify credential presentations. |

## 🛠️ Technology Stack

### Frontend
- React
- TypeScript
- Vite
- Tailwind CSS

### Backend
- Java 21
- Spring Boot 3.5.16
- Spring Security
- Spring Data JPA
- Hibernate
- Maven

### Database
- MySQL 8.0

### Security and Cryptography
- JSON Web Tokens (JWT)
- BCrypt
- Ed25519 Digital Signatures
- SD-JWT Selective Disclosure
- SHA-256
- AES-256-GCM

### Development Tools
- Visual Studio Code
- Git and GitHub
- Node.js
- Maven

## 🔐 Security Architecture

The project incorporates multiple security mechanisms:

| Technology | Purpose |
|---|---|
| JWT | Stateless user authentication |
| BCrypt | Secure password hashing |
| Ed25519 | Digital signing and signature verification |
| SD-JWT | Selective disclosure of credential claims |
| SHA-256 | Disclosure digest generation |
| AES-256-GCM | Encryption of stored credential data |
| Role-Based Access Control | Restricts operations according to user roles |

**Selective Disclosure Example:**

Suppose a verifier needs to check a student's degree and graduation year.

Instead of sharing the complete academic credential, the student can approve the disclosure of only the required claims.

This reduces unnecessary exposure of personal academic information.

## 🏗️ System Architecture

The application follows a frontend-backend architecture.

```text
             USERS
               |
    +----------+----------+
    |          |          |
   Admin   Institution  Student
               |
            Verifier
               |
               v
       React + TypeScript
          (Frontend)
               |
          REST APIs
               |
               v
       Spring Boot Backend
               |
      +--------+---------+
      |        |         |
 Authentication Business  Cryptographic
   & Security    Logic      Services
      |        |         |
      +--------+---------+
               |
               v
           MySQL DB
```

## 📂 Project Structure

The repository is organized into frontend and backend components.

```text
Academic-Credential-Verification/
│
├── frontend/
│   ├── src/
│   │   ├── components/
│   │   ├── pages/
│   │   ├── services/
│   │   └── ...
│   ├── public/
│   ├── package.json
│   └── ...
│
├── backend/
│   ├── src/
│   │   ├── main/
│   │   │   ├── java/
│   │   │   └── resources/
│   │   └── test/
│   ├── pom.xml
│   └── ...
│
├── docker-compose.yml
├── .env.example
└── README.md
```

*Note: The directory names above represent the intended organization. Adjust them if your repository uses different folder names.*

## ⚙️ Installation and Setup

### Prerequisites

Install the following before running the application:

- Java Development Kit (JDK) 21
- Maven 3.9+
- Node.js 20+
- MySQL 8.0+
- Git

### 1. Clone the Repository

```bash
git clone <YOUR_GITHUB_REPOSITORY_URL>
```

```bash
cd Academic-Credential-Verification
```

### 2. Database Configuration

Create a MySQL database:

```sql
CREATE DATABASE acvs_db;
```

Configure the database connection using the environment variables supported by the backend.

Example:

```env
DB_USERNAME=your_mysql_username
DB_PASSWORD=your_mysql_password
DB_HOST=localhost
DB_PORT=3306
DB_NAME=acvs_db
JPA_DDL_AUTO=validate
```

Do not commit actual database credentials or passwords to GitHub.

### 3. Backend Setup

Navigate to the backend directory:

```bash
cd backend
```

Configure the required environment variables and signing-key storage settings.

Run the backend:

```bash
mvn spring-boot:run
```

The backend starts using the configured application port.

### 4. Frontend Setup

Open another terminal and navigate to the frontend directory:

```bash
cd frontend
```

Install dependencies:

```bash
npm install
```

Start the development server:

```bash
npm run dev
```

Open the local URL displayed in the terminal to access the application.

## 🧪 Testing

The application has been evaluated through backend testing and frontend build validation.

Testing covers:

- User registration and authentication.
- JWT authentication and authorization.
- Administrator and institution workflows.
- Credential issuance.
- Digital signature operations.
- Selective disclosure.
- Credential verification.
- Credential revocation.
- Audit logging.
- Access control and security validation.

Run backend tests:

```bash
cd backend
mvn test
```

Build the frontend:

```bash
cd frontend
npm run build
```

## 📊 Performance Evaluation

The project was evaluated using repeated local measurements.

| Operation | Average Response Time |
|---|---:|
| Credential Issuance | 35.90 ms |
| Credential Verification | 13.27 ms |
| Disclosure Approval | 19.55 ms |
| Disclosure Verification | 15.08 ms |
| Share-Link Resolution | 9.02 ms |

**Evaluation Environment:**
- Operating System: Windows 11
- Java: 21.0.13.1
- H2 Database: 2.3.232 (MySQL compatibility mode)
- Measurement repetitions: 20

These measurements represent the local experimental environment and should not be interpreted as production cloud performance.

## 🚀 Future Enhancements

- Integration with university management systems.
- Interoperability with standardized verifiable credential platforms.
- Production cloud deployment and evaluation.
- Zero-Knowledge Proof-based predicate verification.
- Large-scale performance and security evaluation.
- Enhanced cross-institution credential interoperability.

## 🎓 Project Information

**Project Title:** Privacy-Preserving and Secure Cloud-Based Academic Credential Verification System

**Department:** Computer Science and Engineering

**Institution:** Saveetha Engineering College, Chennai

**Academic Batch:** 2023–2027

**Project Domain:** Cybersecurity, Digital Identity, Privacy-Preserving Systems and Academic Credential Verification

## 👨‍💻 Contributors

- Shanmuga Raj .K 
- Vineela Shaik
- Elamukilan .G

## 📄 License

This project is developed for academic and research purposes.

A suitable open-source license can be added if the project is intended for public reuse.

---

**Privacy-Preserving and Secure Academic Credential Verification through Cryptographic Security and Selective Disclosure.**
