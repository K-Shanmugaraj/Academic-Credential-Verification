export type Role = 'ADMIN' | 'INSTITUTION' | 'STUDENT' | 'VERIFIER';

export type PermittedSelfRegisterRole = 'STUDENT' | 'VERIFIER';

export type AccountStatus = 'ACTIVE' | 'PENDING_APPROVAL' | 'REJECTED' | 'SUSPENDED';

export interface UserProfile {
  id: number;
  fullName: string;
  email: string;
  role: Role;
  status: AccountStatus;
  organizationName: string | null;
  trustedIssuer: boolean;
  reviewedAt: string | null;
  reviewedBy: string | null;
  rejectionReason: string | null;
  createdAt: string;
  updatedAt: string;
}

export interface AuthResponse {
  accessToken: string;
  tokenType: string;
  expiresInMs: number;
  user: UserProfile;
}

export interface RegisterPayload {
  fullName: string;
  email: string;
  password: string;
  role: PermittedSelfRegisterRole;
  organizationName?: string;
}

export interface InstitutionApplicationPayload {
  fullName: string;
  email: string;
  password: string;
  organizationName: string;
}

export interface InstitutionApplicationResponse {
  message: string;
  user: UserProfile;
}

export interface LoginPayload {
  email: string;
  password: string;
}

export interface DashboardSummary {
  role: Role;
  email: string;
  fullName: string;
  status: AccountStatus;
  trustedIssuer: boolean;
  message: string;
}

export interface ApiErrorResponse {
  status: number;
  error: string;
  message: string;
  timestamp: string;
}
