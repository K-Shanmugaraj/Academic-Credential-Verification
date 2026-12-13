import type { Role } from './auth';

export interface AuditLogEntry {
  id: number;
  action: string;
  actorEmail: string;
  targetUserId: number | null;
  targetEmail: string | null;
  targetRole: Role | null;
  details: string;
  createdAt: string;
}

export interface AdminDashboardSummary {
  totalStudents: number;
  totalVerifiers: number;
  totalInstitutions: number;
  pendingInstitutions: number;
  approvedInstitutions: number;
  rejectedInstitutions: number;
  suspendedUsers: number;
  recentActivities: AuditLogEntry[];
}
