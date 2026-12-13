import { useCallback, useEffect, useState } from 'react';
import {
  AlertCircle,
  CheckCircle2,
  Loader2,
  Search,
  UserCheck,
  UserX,
} from 'lucide-react';
import { AdminLayout } from '../../components/AdminLayout';
import { ConfirmDialog } from '../../components/ConfirmDialog';
import { RoleBadge, StatusBadge } from '../../components/StatusBadge';
import { useAuth } from '../../context/AuthContext';
import {
  extractApiErrorMessage,
  fetchAdminUsers,
  updateAdminUserStatus,
} from '../../services/api';
import type { AccountStatus, Role, UserProfile } from '../../types/auth';
import { formatTimestamp } from '../../utils/format';

type PendingStatusChange = {
  user: UserProfile;
  nextStatus: 'ACTIVE' | 'SUSPENDED';
} | null;

export function AdminUsersPage() {
  const { user: currentUser } = useAuth();
  const [users, setUsers] = useState<UserProfile[]>([]);
  const [roleFilter, setRoleFilter] = useState<Role | ''>('');
  const [statusFilter, setStatusFilter] = useState<AccountStatus | ''>('');
  const [searchTerm, setSearchTerm] = useState('');

  const [isLoading, setIsLoading] = useState(true);
  const [errorMessage, setErrorMessage] = useState<string | null>(null);
  const [successMessage, setSuccessMessage] = useState<string | null>(null);

  const [pendingChange, setPendingChange] = useState<PendingStatusChange>(null);
  const [isMutating, setIsMutating] = useState(false);

  const loadUsers = useCallback(async () => {
    setIsLoading(true);
    setErrorMessage(null);
    try {
      const data = await fetchAdminUsers({
        role: roleFilter,
        status: statusFilter,
        search: searchTerm,
      });
      setUsers(data);
    } catch (error) {
      setErrorMessage(extractApiErrorMessage(error));
    } finally {
      setIsLoading(false);
    }
  }, [roleFilter, statusFilter, searchTerm]);

  useEffect(() => {
    void loadUsers();
  }, [loadUsers]);

  async function handleConfirmStatusChange() {
    if (!pendingChange) {
      return;
    }

    setIsMutating(true);
    setErrorMessage(null);
    setSuccessMessage(null);

    try {
      const updated = await updateAdminUserStatus(
        pendingChange.user.id,
        pendingChange.nextStatus
      );
      setSuccessMessage(
        `${
          pendingChange.nextStatus === 'ACTIVE' ? 'Activated' : 'Deactivated'
        } account for ${updated.email}.`
      );
      setPendingChange(null);
      await loadUsers();
    } catch (error) {
      setErrorMessage(extractApiErrorMessage(error));
      setPendingChange(null);
    } finally {
      setIsMutating(false);
    }
  }

  return (
    <AdminLayout
      title="User Management"
      subtitle="Search and filter students, verifiers, institutions, and administrators; activate or deactivate accounts."
    >
      <div className="mb-6 grid gap-3 md:grid-cols-4">
        <div className="relative md:col-span-2">
          <Search className="pointer-events-none absolute top-1/2 left-3 h-4 w-4 -translate-y-1/2 text-slate-500" />
          <input
            type="search"
            value={searchTerm}
            onChange={(e) => setSearchTerm(e.target.value)}
            placeholder="Search by name, email, or organization..."
            className="w-full rounded-xl border border-slate-800 bg-slate-900 py-2 pr-3.5 pl-9 text-sm text-white placeholder-slate-500 focus:border-purple-500 focus:outline-none"
          />
        </div>

        <select
          aria-label="Filter by role"
          value={roleFilter}
          onChange={(e) => setRoleFilter(e.target.value as Role | '')}
          className="rounded-xl border border-slate-800 bg-slate-900 px-3.5 py-2 text-sm text-slate-200 focus:border-purple-500 focus:outline-none"
        >
          <option value="">All Roles</option>
          <option value="STUDENT">STUDENT</option>
          <option value="VERIFIER">VERIFIER</option>
          <option value="INSTITUTION">INSTITUTION</option>
          <option value="ADMIN">ADMIN</option>
        </select>

        <select
          aria-label="Filter by status"
          value={statusFilter}
          onChange={(e) => setStatusFilter(e.target.value as AccountStatus | '')}
          className="rounded-xl border border-slate-800 bg-slate-900 px-3.5 py-2 text-sm text-slate-200 focus:border-purple-500 focus:outline-none"
        >
          <option value="">All Statuses</option>
          <option value="ACTIVE">ACTIVE</option>
          <option value="PENDING_APPROVAL">PENDING_APPROVAL</option>
          <option value="REJECTED">REJECTED</option>
          <option value="SUSPENDED">SUSPENDED</option>
        </select>
      </div>

      {errorMessage && (
        <div
          role="alert"
          className="mb-5 flex items-start gap-2.5 rounded-xl border border-rose-500/30 bg-rose-950/40 p-4 text-sm text-rose-200"
        >
          <AlertCircle className="mt-0.5 h-4 w-4 shrink-0 text-rose-400" />
          <span>{errorMessage}</span>
        </div>
      )}

      {successMessage && (
        <div
          role="status"
          className="mb-5 flex items-start gap-2.5 rounded-xl border border-emerald-500/30 bg-emerald-950/40 p-4 text-sm text-emerald-200"
        >
          <CheckCircle2 className="mt-0.5 h-4 w-4 shrink-0 text-emerald-400" />
          <span>{successMessage}</span>
        </div>
      )}

      <div className="overflow-hidden rounded-2xl border border-slate-800 bg-slate-900/75 shadow-lg">
        {isLoading ? (
          <div className="flex items-center gap-2.5 p-8 text-sm text-slate-300">
            <Loader2 className="h-5 w-5 animate-spin text-purple-400" />
            <span>Loading users...</span>
          </div>
        ) : users.length === 0 ? (
          <div className="p-8 text-center text-sm text-slate-400">
            No user accounts match the current search and filter criteria.
          </div>
        ) : (
          <div className="overflow-x-auto">
            <table className="w-full text-left text-sm">
              <thead className="border-b border-slate-800 bg-slate-950/60 text-xs uppercase tracking-wider text-slate-400">
                <tr>
                  <th className="px-5 py-3.5">User</th>
                  <th className="px-5 py-3.5">Role</th>
                  <th className="px-5 py-3.5">Status</th>
                  <th className="px-5 py-3.5">Joined</th>
                  <th className="px-5 py-3.5 text-right">Moderation</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-800">
                {users.map((entry) => {
                  const isSelf = currentUser?.id === entry.id;
                  const isUnapprovedInstitution =
                    entry.role === 'INSTITUTION' && !entry.trustedIssuer;
                  const canDeactivate = entry.status === 'ACTIVE' && !isSelf;
                  const canActivate =
                    entry.status === 'SUSPENDED' && !isUnapprovedInstitution;

                  return (
                    <tr key={entry.id} className="hover:bg-slate-800/30">
                      <td className="px-5 py-4">
                        <div className="font-semibold text-white">
                          {entry.fullName}
                          {isSelf && (
                            <span className="ml-2 rounded bg-slate-800 px-1.5 py-0.5 text-[10px] text-slate-300">
                              You
                            </span>
                          )}
                        </div>
                        <div className="font-mono text-xs text-slate-400">{entry.email}</div>
                        {entry.organizationName && (
                          <div className="mt-0.5 text-xs text-slate-300">
                            {entry.organizationName}
                          </div>
                        )}
                      </td>

                      <td className="px-5 py-4">
                        <RoleBadge role={entry.role} />
                      </td>

                      <td className="px-5 py-4">
                        <StatusBadge status={entry.status} />
                      </td>

                      <td className="px-5 py-4 font-mono text-xs text-slate-300">
                        {formatTimestamp(entry.createdAt)}
                      </td>

                      <td className="px-5 py-4 text-right">
                        {canDeactivate && (
                          <button
                            type="button"
                            onClick={() =>
                              setPendingChange({ user: entry, nextStatus: 'SUSPENDED' })
                            }
                            className="inline-flex items-center gap-1.5 rounded-lg border border-rose-500/40 bg-rose-500/10 px-3 py-1.5 text-xs font-semibold text-rose-200 transition hover:bg-rose-500/20"
                          >
                            <UserX className="h-3.5 w-3.5" />
                            Deactivate
                          </button>
                        )}
                        {canActivate && (
                          <button
                            type="button"
                            onClick={() =>
                              setPendingChange({ user: entry, nextStatus: 'ACTIVE' })
                            }
                            className="inline-flex items-center gap-1.5 rounded-lg bg-emerald-500 px-3 py-1.5 text-xs font-semibold text-slate-950 transition hover:bg-emerald-400"
                          >
                            <UserCheck className="h-3.5 w-3.5" />
                            Activate
                          </button>
                        )}
                        {!canDeactivate && !canActivate && (
                          <span className="text-xs text-slate-500">
                            {isSelf
                              ? 'Current session'
                              : isUnapprovedInstitution
                                ? 'Review in Institutions'
                                : '—'}
                          </span>
                        )}
                      </td>
                    </tr>
                  );
                })}
              </tbody>
            </table>
          </div>
        )}
      </div>

      <ConfirmDialog
        open={pendingChange !== null}
        title={
          pendingChange?.nextStatus === 'SUSPENDED'
            ? 'Deactivate User Account'
            : 'Activate User Account'
        }
        description={
          pendingChange?.nextStatus === 'SUSPENDED'
            ? `Suspend "${pendingChange.user.email}"? The user will immediately lose API access and be unable to sign in.`
            : `Reactivate "${pendingChange?.user.email}" so they can sign in again?`
        }
        confirmLabel={
          pendingChange?.nextStatus === 'SUSPENDED'
            ? 'Confirm Deactivation'
            : 'Confirm Activation'
        }
        variant={pendingChange?.nextStatus === 'SUSPENDED' ? 'danger' : 'primary'}
        isSubmitting={isMutating}
        onCancel={() => setPendingChange(null)}
        onConfirm={handleConfirmStatusChange}
      />
    </AdminLayout>
  );
}
