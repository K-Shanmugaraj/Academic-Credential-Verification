import { useCallback, useEffect, useState } from 'react';
import {
  AlertCircle,
  CheckCircle2,
  Loader2,
  Search,
  XCircle,
} from 'lucide-react';
import { AdminLayout } from '../../components/AdminLayout';
import { ConfirmDialog } from '../../components/ConfirmDialog';
import { StatusBadge } from '../../components/StatusBadge';
import {
  approveAdminInstitution,
  extractApiErrorMessage,
  fetchAdminInstitutions,
  rejectAdminInstitution,
} from '../../services/api';
import type { AccountStatus, UserProfile } from '../../types/auth';
import { formatTimestamp } from '../../utils/format';

type StatusFilter = '' | 'PENDING_APPROVAL' | 'ACTIVE' | 'REJECTED';

const STATUS_TABS: { label: string; value: StatusFilter }[] = [
  { label: 'All', value: '' },
  { label: 'Pending', value: 'PENDING_APPROVAL' },
  { label: 'Approved', value: 'ACTIVE' },
  { label: 'Rejected', value: 'REJECTED' },
];

type PendingAction =
  | { type: 'APPROVE'; institution: UserProfile }
  | { type: 'REJECT'; institution: UserProfile }
  | null;

export function AdminInstitutionsPage() {
  const [institutions, setInstitutions] = useState<UserProfile[]>([]);
  const [statusFilter, setStatusFilter] = useState<StatusFilter>('');
  const [searchTerm, setSearchTerm] = useState('');
  const [isLoading, setIsLoading] = useState(true);
  const [errorMessage, setErrorMessage] = useState<string | null>(null);
  const [successMessage, setSuccessMessage] = useState<string | null>(null);

  const [pendingAction, setPendingAction] = useState<PendingAction>(null);
  const [isMutating, setIsMutating] = useState(false);

  const loadInstitutions = useCallback(async () => {
    setIsLoading(true);
    setErrorMessage(null);
    try {
      const data = await fetchAdminInstitutions({
        status: statusFilter,
        search: searchTerm,
      });
      setInstitutions(data);
    } catch (error) {
      setErrorMessage(extractApiErrorMessage(error));
    } finally {
      setIsLoading(false);
    }
  }, [statusFilter, searchTerm]);

  useEffect(() => {
    void loadInstitutions();
  }, [loadInstitutions]);

  async function handleConfirmDecision(reason?: string) {
    if (!pendingAction) {
      return;
    }

    setIsMutating(true);
    setErrorMessage(null);
    setSuccessMessage(null);

    try {
      const target = pendingAction.institution;
      if (pendingAction.type === 'APPROVE') {
        const updated = await approveAdminInstitution(target.id);
        setSuccessMessage(
          `Approved ${updated.organizationName || updated.email} as a trusted issuer.`
        );
      } else {
        const updated = await rejectAdminInstitution(target.id, reason);
        setSuccessMessage(
          `Rejected institution request for ${updated.organizationName || updated.email}.`
        );
      }
      setPendingAction(null);
      await loadInstitutions();
    } catch (error) {
      setErrorMessage(extractApiErrorMessage(error));
      setPendingAction(null);
    } finally {
      setIsMutating(false);
    }
  }

  return (
    <AdminLayout
      title="Institution Management"
      subtitle="Review onboarding requests, verify institution contacts, and approve or reject trusted issuers."
    >
      <div className="mb-6 flex flex-col gap-4 md:flex-row md:items-center md:justify-between">
        <div className="flex flex-wrap gap-2">
          {STATUS_TABS.map((tab) => (
            <button
              key={tab.label}
              type="button"
              onClick={() => setStatusFilter(tab.value)}
              className={`rounded-xl px-3.5 py-2 text-xs font-semibold transition ${
                statusFilter === tab.value
                  ? 'bg-purple-500 text-white'
                  : 'border border-slate-800 bg-slate-900 text-slate-300 hover:bg-slate-800'
              }`}
            >
              {tab.label}
            </button>
          ))}
        </div>

        <div className="relative w-full md:w-72">
          <Search className="pointer-events-none absolute top-1/2 left-3 h-4 w-4 -translate-y-1/2 text-slate-500" />
          <input
            type="search"
            value={searchTerm}
            onChange={(e) => setSearchTerm(e.target.value)}
            placeholder="Search institution, contact, email..."
            className="w-full rounded-xl border border-slate-800 bg-slate-900 py-2 pr-3.5 pl-9 text-sm text-white placeholder-slate-500 focus:border-purple-500 focus:outline-none"
          />
        </div>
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
            <span>Loading institution requests...</span>
          </div>
        ) : institutions.length === 0 ? (
          <div className="p-8 text-center text-sm text-slate-400">
            No institution requests match the current filter.
          </div>
        ) : (
          <div className="overflow-x-auto">
            <table className="w-full text-left text-sm">
              <thead className="border-b border-slate-800 bg-slate-950/60 text-xs uppercase tracking-wider text-slate-400">
                <tr>
                  <th className="px-5 py-3.5">Institution &amp; Contact</th>
                  <th className="px-5 py-3.5">Submitted</th>
                  <th className="px-5 py-3.5">Status</th>
                  <th className="px-5 py-3.5">Review History</th>
                  <th className="px-5 py-3.5 text-right">Actions</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-800">
                {institutions.map((inst) => {
                  const canApprove =
                    inst.status === 'PENDING_APPROVAL' || inst.status === 'REJECTED';
                  const canReject =
                    inst.status === 'PENDING_APPROVAL' || inst.status === 'ACTIVE';

                  return (
                    <tr key={inst.id} className="hover:bg-slate-800/30">
                      <td className="px-5 py-4">
                        <div className="font-semibold text-white">
                          {inst.organizationName || 'Unnamed Institution'}
                        </div>
                        <div className="mt-0.5 text-xs text-slate-300">{inst.fullName}</div>
                        <div className="font-mono text-xs text-slate-400">{inst.email}</div>
                      </td>

                      <td className="px-5 py-4 font-mono text-xs text-slate-300">
                        {formatTimestamp(inst.createdAt)}
                      </td>

                      <td className="px-5 py-4">
                        <div className="flex flex-col items-start gap-1.5">
                          <StatusBadge status={inst.status as AccountStatus} />
                          {inst.trustedIssuer && (
                            <span className="rounded bg-emerald-500/15 px-2 py-0.5 font-mono text-[10px] font-semibold text-emerald-300">
                              TRUSTED_ISSUER
                            </span>
                          )}
                        </div>
                      </td>

                      <td className="px-5 py-4 text-xs text-slate-300">
                        {inst.reviewedAt ? (
                          <div>
                            <div className="font-mono text-slate-200">
                              {formatTimestamp(inst.reviewedAt)}
                            </div>
                            {inst.reviewedBy && (
                              <div className="text-slate-400">By {inst.reviewedBy}</div>
                            )}
                            {inst.rejectionReason && (
                              <div className="mt-1 text-rose-300">
                                Reason: {inst.rejectionReason}
                              </div>
                            )}
                          </div>
                        ) : (
                          <span className="text-slate-500">Awaiting review</span>
                        )}
                      </td>

                      <td className="px-5 py-4 text-right">
                        <div className="inline-flex items-center gap-2">
                          {canApprove && (
                            <button
                              type="button"
                              onClick={() =>
                                setPendingAction({ type: 'APPROVE', institution: inst })
                              }
                              className="inline-flex items-center gap-1.5 rounded-lg bg-emerald-500 px-3 py-1.5 text-xs font-semibold text-slate-950 transition hover:bg-emerald-400"
                            >
                              <CheckCircle2 className="h-3.5 w-3.5" />
                              Approve
                            </button>
                          )}
                          {canReject && (
                            <button
                              type="button"
                              onClick={() =>
                                setPendingAction({ type: 'REJECT', institution: inst })
                              }
                              className="inline-flex items-center gap-1.5 rounded-lg border border-rose-500/40 bg-rose-500/10 px-3 py-1.5 text-xs font-semibold text-rose-200 transition hover:bg-rose-500/20"
                            >
                              <XCircle className="h-3.5 w-3.5" />
                              Reject
                            </button>
                          )}
                        </div>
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
        open={pendingAction !== null}
        title={
          pendingAction?.type === 'APPROVE'
            ? 'Approve Institution Account'
            : 'Reject Institution Request'
        }
        description={
          pendingAction?.type === 'APPROVE'
            ? `Approve "${
                pendingAction.institution.organizationName || pendingAction.institution.email
              }" as an active trusted credential issuer?`
            : `Reject onboarding request for "${
                pendingAction?.institution.organizationName ||
                pendingAction?.institution.email
              }"? They will not be able to log in.`
        }
        confirmLabel={
          pendingAction?.type === 'APPROVE' ? 'Confirm Approval' : 'Confirm Rejection'
        }
        variant={pendingAction?.type === 'REJECT' ? 'danger' : 'primary'}
        showReasonInput={pendingAction?.type === 'REJECT'}
        reasonLabel="Rejection Reason (recorded in audit log)"
        reasonPlaceholder="e.g., Unable to verify institutional domain or accreditation."
        isSubmitting={isMutating}
        onCancel={() => setPendingAction(null)}
        onConfirm={handleConfirmDecision}
      />
    </AdminLayout>
  );
}
