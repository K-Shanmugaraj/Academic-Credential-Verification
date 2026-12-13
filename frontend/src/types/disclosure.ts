import type { UserProfile } from './auth';

export type CredentialClaim =
  | 'STUDENT_NAME'
  | 'REGISTRATION_NUMBER'
  | 'DEGREE'
  | 'DEPARTMENT'
  | 'GRADUATION_YEAR'
  | 'CGPA'
  | 'ISSUE_DATE';

export const CLAIM_OPTIONS: { value: CredentialClaim; label: string }[] = [
  { value: 'DEGREE', label: 'Degree' },
  { value: 'DEPARTMENT', label: 'Department' },
  { value: 'GRADUATION_YEAR', label: 'Graduation Year' },
  { value: 'CGPA', label: 'CGPA' },
  { value: 'REGISTRATION_NUMBER', label: 'Registration Number' },
  { value: 'STUDENT_NAME', label: 'Student Name' },
  { value: 'ISSUE_DATE', label: 'Issue Date' },
];

export const CLAIM_LABELS: Record<string, string> = {
  studentName: 'Student Name',
  registrationNumber: 'Registration Number',
  degree: 'Degree',
  department: 'Department',
  graduationYear: 'Graduation Year',
  cgpa: 'CGPA',
  issueDate: 'Issue Date',
  STUDENT_NAME: 'Student Name',
  REGISTRATION_NUMBER: 'Registration Number',
  DEGREE: 'Degree',
  DEPARTMENT: 'Department',
  GRADUATION_YEAR: 'Graduation Year',
  CGPA: 'CGPA',
  ISSUE_DATE: 'Issue Date',
};

export type DisclosureRequestStatus = 'PENDING' | 'APPROVED' | 'REJECTED' | 'EXPIRED';

export interface DisclosureRequestRecord {
  id: number;
  requestCode: string;
  credentialId: string;
  status: DisclosureRequestStatus;
  requestedClaims: CredentialClaim[];
  purpose: string;
  verifierName: string;
  verifierEmail: string;
  verifierOrganization: string | null;
  expiresAt: string;
  consentExpiresAt: string | null;
  respondedAt: string | null;
  rejectionReason: string | null;
  verifiedAt: string | null;
  createdAt: string;
  hasPresentation: boolean;
  disclosedClaims: Record<string, string>;
}

export interface DisclosureVerificationResult {
  requestId: number;
  requestCode: string;
  credentialId: string;
  cryptographicallyValid: boolean;
  signatureValid: boolean;
  digestMatchValid: boolean;
  issuerTrusted: boolean;
  issuerName: string;
  signingKeyId: string;
  algorithm: string;
  disclosedClaims: Record<string, string>;
  undisclosedClaimCount: number;
  verifiedAt: string;
  errorMessage: string | null;
}

export interface VerifierDashboardData {
  verifier: UserProfile;
  totalRequests: number;
  pendingRequests: number;
  approvedRequests: number;
  rejectedRequests: number;
  expiredRequests: number;
  requests: DisclosureRequestRecord[];
}

export interface CreateDisclosurePayload {
  credentialId: string;
  requestedClaims: CredentialClaim[];
  purpose: string;
  expiryHours?: number;
}

export interface ShareLinkRecord {
  id: number;
  shareToken: string;
  credentialId: string;
  degree: string;
  institutionName: string;
  expiresAt: string;
  revoked: boolean;
  revokedAt: string | null;
  accessCount: number;
  active: boolean;
  createdAt: string;
}

export interface ShareLinkResolution {
  shareToken: string;
  credentialId: string;
  institutionName: string;
  credentialStatus: 'ISSUED' | 'REVOKED';
  expiresAt: string;
  active: boolean;
  message: string;
}
