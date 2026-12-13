import axios from 'axios';
import type { HealthResponse } from '../types/health';
import type { AdminDashboardSummary, AuditLogEntry } from '../types/admin';
import type {
  CredentialRecord,
  InstitutionDashboardData,
  IssueCredentialPayload,
  RegisteredStudentOption,
  StudentDashboardData,
} from '../types/credential';
import type {
  CreateDisclosurePayload,
  DisclosureRequestRecord,
  DisclosureVerificationResult,
  ShareLinkRecord,
  ShareLinkResolution,
  VerifierDashboardData,
} from '../types/disclosure';
import type {
  AccountStatus,
  ApiErrorResponse,
  AuthResponse,
  DashboardSummary,
  InstitutionApplicationPayload,
  InstitutionApplicationResponse,
  LoginPayload,
  RegisterPayload,
  Role,
  UserProfile,
} from '../types/auth';

export const API_BASE_URL =
  import.meta.env.VITE_API_BASE_URL || 'http://localhost:8080/api';

const TOKEN_STORAGE_KEY = 'acvs_access_token';

type UnauthorizedHandler = () => void;
let unauthorizedHandler: UnauthorizedHandler | null = null;

export function setUnauthorizedHandler(handler: UnauthorizedHandler | null): void {
  unauthorizedHandler = handler;
}

export function getStoredAccessToken(): string | null {
  try {
    return sessionStorage.getItem(TOKEN_STORAGE_KEY);
  } catch {
    return null;
  }
}

export function setStoredAccessToken(token: string): void {
  sessionStorage.setItem(TOKEN_STORAGE_KEY, token);
}

export function clearStoredAccessToken(): void {
  try {
    sessionStorage.removeItem(TOKEN_STORAGE_KEY);
  } catch {
    // Ignore storage access errors in restricted browser contexts
  }
}

export const apiClient = axios.create({
  baseURL: API_BASE_URL,
  timeout: 8000,
  headers: {
    'Content-Type': 'application/json',
    Accept: 'application/json',
  },
});

apiClient.interceptors.request.use((config) => {
  const token = getStoredAccessToken();
  if (token) {
    config.headers.Authorization = `Bearer ${token}`;
  }
  return config;
});

apiClient.interceptors.response.use(
  (response) => response,
  (error) => {
    if (axios.isAxiosError(error) && error.response?.status === 401) {
      const requestUrl = error.config?.url ?? '';
      const isAuthEndpoint =
        requestUrl.includes('/auth/login') || requestUrl.includes('/auth/register');
      if (!isAuthEndpoint && getStoredAccessToken()) {
        clearStoredAccessToken();
        unauthorizedHandler?.();
      }
    }
    return Promise.reject(error);
  }
);

export function extractApiErrorMessage(error: unknown): string {
  if (axios.isAxiosError<ApiErrorResponse>(error)) {
    const serverMessage = error.response?.data?.message;
    if (serverMessage) {
      return serverMessage;
    }
    if (error.message) {
      return error.message;
    }
  }
  if (error instanceof Error) {
    return error.message;
  }
  return 'An unexpected error occurred';
}

export async function checkBackendHealth(): Promise<HealthResponse> {
  const response = await apiClient.get<HealthResponse>('/health');
  return response.data;
}

export async function registerUser(payload: RegisterPayload): Promise<AuthResponse> {
  const response = await apiClient.post<AuthResponse>('/auth/register', payload);
  return response.data;
}

export async function submitInstitutionRequest(
  payload: InstitutionApplicationPayload
): Promise<InstitutionApplicationResponse> {
  const response = await apiClient.post<InstitutionApplicationResponse>(
    '/auth/institution-requests',
    payload
  );
  return response.data;
}

export async function loginUser(payload: LoginPayload): Promise<AuthResponse> {
  const response = await apiClient.post<AuthResponse>('/auth/login', payload);
  return response.data;
}

export async function fetchCurrentUser(): Promise<UserProfile> {
  const response = await apiClient.get<UserProfile>('/auth/me');
  return response.data;
}

export async function fetchRoleDashboard(role: Role): Promise<DashboardSummary> {
  const segment = role.toLowerCase();
  const response = await apiClient.get<DashboardSummary>(`/${segment}/dashboard`);
  return response.data;
}

export async function fetchAdminDashboard(): Promise<AdminDashboardSummary> {
  const response = await apiClient.get<AdminDashboardSummary>('/admin/dashboard');
  return response.data;
}

export async function fetchAdminInstitutions(params?: {
  status?: AccountStatus | '';
  search?: string;
}): Promise<UserProfile[]> {
  const response = await apiClient.get<UserProfile[]>('/admin/institutions', {
    params: {
      status: params?.status || undefined,
      search: params?.search?.trim() || undefined,
    },
  });
  return response.data;
}

export async function approveAdminInstitution(id: number): Promise<UserProfile> {
  const response = await apiClient.post<UserProfile>(`/admin/institutions/${id}/approve`);
  return response.data;
}

export async function rejectAdminInstitution(
  id: number,
  reason?: string
): Promise<UserProfile> {
  const response = await apiClient.post<UserProfile>(`/admin/institutions/${id}/reject`, {
    reason: reason?.trim() || undefined,
  });
  return response.data;
}

export async function fetchAdminUsers(params?: {
  role?: Role | '';
  status?: AccountStatus | '';
  search?: string;
}): Promise<UserProfile[]> {
  const response = await apiClient.get<UserProfile[]>('/admin/users', {
    params: {
      role: params?.role || undefined,
      status: params?.status || undefined,
      search: params?.search?.trim() || undefined,
    },
  });
  return response.data;
}

export async function updateAdminUserStatus(
  id: number,
  status: 'ACTIVE' | 'SUSPENDED'
): Promise<UserProfile> {
  const response = await apiClient.patch<UserProfile>(`/admin/users/${id}/status`, {
    status,
  });
  return response.data;
}

export async function fetchAdminAuditLogs(params?: {
  action?: string;
  search?: string;
}): Promise<AuditLogEntry[]> {
  const response = await apiClient.get<AuditLogEntry[]>('/admin/audit-logs', {
    params: {
      action: params?.action || undefined,
      search: params?.search?.trim() || undefined,
    },
  });
  return response.data;
}

export async function fetchInstitutionDashboard(): Promise<InstitutionDashboardData> {
  const response = await apiClient.get<InstitutionDashboardData>('/institution/dashboard');
  return response.data;
}

export async function searchRegisteredStudents(
  search?: string
): Promise<RegisteredStudentOption[]> {
  const response = await apiClient.get<RegisteredStudentOption[]>('/institution/students', {
    params: { search: search?.trim() || undefined },
  });
  return response.data;
}

export async function issueAcademicCredential(
  payload: IssueCredentialPayload
): Promise<CredentialRecord> {
  const response = await apiClient.post<CredentialRecord>('/institution/credentials', payload);
  return response.data;
}

export async function revokeAcademicCredential(
  credentialId: string,
  reason: string
): Promise<CredentialRecord> {
  const response = await apiClient.post<CredentialRecord>(
    `/institution/credentials/${credentialId}/revoke`,
    { reason }
  );
  return response.data;
}

export async function fetchStudentDashboard(): Promise<StudentDashboardData> {
  const response = await apiClient.get<StudentDashboardData>('/student/dashboard');
  return response.data;
}

export async function fetchStudentDisclosureRequests(): Promise<DisclosureRequestRecord[]> {
  const response = await apiClient.get<DisclosureRequestRecord[]>('/student/disclosure-requests');
  return response.data;
}

export async function approveStudentDisclosureRequest(
  id: number,
  consentDurationHours?: number
): Promise<DisclosureRequestRecord> {
  const response = await apiClient.post<DisclosureRequestRecord>(
    `/student/disclosure-requests/${id}/approve`,
    { consentDurationHours }
  );
  return response.data;
}

export async function rejectStudentDisclosureRequest(
  id: number,
  reason?: string
): Promise<DisclosureRequestRecord> {
  const response = await apiClient.post<DisclosureRequestRecord>(
    `/student/disclosure-requests/${id}/reject`,
    { reason: reason?.trim() || undefined }
  );
  return response.data;
}

export async function fetchVerifierDashboard(): Promise<VerifierDashboardData> {
  const response = await apiClient.get<VerifierDashboardData>('/verifier/dashboard');
  return response.data;
}

export async function createVerifierDisclosureRequest(
  payload: CreateDisclosurePayload
): Promise<DisclosureRequestRecord> {
  const response = await apiClient.post<DisclosureRequestRecord>(
    '/verifier/disclosure-requests',
    payload
  );
  return response.data;
}

export async function verifyDisclosurePresentation(
  id: number
): Promise<DisclosureVerificationResult> {
  const response = await apiClient.post<DisclosureVerificationResult>(
    `/verifier/disclosure-requests/${id}/verify`
  );
  return response.data;
}

export async function createCredentialShareLink(
  credentialId: string,
  expiryHours = 24
): Promise<ShareLinkRecord> {
  const response = await apiClient.post<ShareLinkRecord>(
    `/student/credentials/${credentialId}/share-links`,
    { expiryHours }
  );
  return response.data;
}

export async function fetchStudentShareLinks(): Promise<ShareLinkRecord[]> {
  const response = await apiClient.get<ShareLinkRecord[]>('/student/share-links');
  return response.data;
}

export async function revokeStudentShareLink(id: number): Promise<ShareLinkRecord> {
  const response = await apiClient.post<ShareLinkRecord>(`/student/share-links/${id}/revoke`);
  return response.data;
}

export async function resolveVerifierShareLink(
  shareToken: string
): Promise<ShareLinkResolution> {
  const response = await apiClient.get<ShareLinkResolution>(
    `/verifier/share-links/${encodeURIComponent(shareToken)}`
  );
  return response.data;
}

export interface ContactFormPayload {
  name: string;
  email: string;
  subject: string;
  message: string;
  website?: string;
}

export async function submitContactForm(
  payload: ContactFormPayload
): Promise<{ message: string }> {
  const response = await apiClient.post<{ message: string }>('/contact', payload);
  return response.data;
}
