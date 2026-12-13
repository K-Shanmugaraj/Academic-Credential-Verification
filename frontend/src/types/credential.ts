import type { UserProfile } from './auth';

export type CredentialStatus = 'ISSUED' | 'REVOKED';

export interface SigningKeyInfo {
  keyId: string;
  algorithm: string;
  publicKeyBase64: string;
  active: boolean;
  createdAt: string;
}

export interface CredentialRecord {
  id: number;
  credentialId: string;
  studentName: string;
  studentEmail: string;
  registrationNumber: string;
  institutionName: string;
  degree: string;
  department: string;
  graduationYear: number;
  cgpa: number;
  issueDate: string;
  payloadHash: string;
  signingKeyId: string;
  signatureAlgorithm: string;
  status: CredentialStatus;
  revocationReason: string | null;
  revokedAt: string | null;
  revokedBy: string | null;
  cryptographicallyVerified: boolean;
  verificationNote: string;
  createdAt: string;
}

export interface InstitutionDashboardData {
  institution: UserProfile;
  signingKey: SigningKeyInfo;
  totalIssuedCredentials: number;
  activeCredentials: number;
  revokedCredentials: number;
  recentCredentials: CredentialRecord[];
}

export interface StudentDashboardData {
  student: UserProfile;
  totalCredentials: number;
  verifiedCredentials: number;
  credentials: CredentialRecord[];
}

export interface RegisteredStudentOption {
  id: number;
  fullName: string;
  email: string;
}

export interface IssueCredentialPayload {
  studentEmail: string;
  studentName: string;
  registrationNumber: string;
  institutionName?: string;
  degree: string;
  department: string;
  graduationYear: number;
  cgpa: number;
  issueDate: string;
}
