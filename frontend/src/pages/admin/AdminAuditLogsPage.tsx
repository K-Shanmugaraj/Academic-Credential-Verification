import { useCallback, useEffect, useState } from 'react';
import { AlertCircle, Loader2, RefreshCw, Search } from 'lucide-react';
import { AdminLayout } from '../../components/AdminLayout';
import { RoleBadge } from '../../components/StatusBadge';
import { extractApiErrorMessage, fetchAdminAuditLogs } from '../../services/api';
import type { AuditLogEntry } from '../../types/admin';
import { formatTimestamp } from '../../utils/format';

const ACTION_OPTIONS = [
  '',
  'KEY_GENERATED',
  'CREDENTIAL_ISSUED',
  'CREDENTIAL_REVOKED',
  'DISCLOSURE_REQUESTED',
  'DISCLOSURE_APPROVED',
  'DISCLOSURE_REJECTED',
  'DISCLOSURE_VERIFIED',
  'DISCLOSURE_EXPIRED',
  'SHARE_LINK_CREATED',
  'SHARE_LINK_REVOKED',
  'SHARE_LINK_RESOLVED',
  'INSTITUTION_APPROVED',
  'INSTITUTION_REJECTED',
  'USER_ACTIVATED',
  'USER_DEACTIVATED',
  'ADMIN_BOOTSTRAP',
  'ADMIN_PROVISIONED',
];

export function AdminAuditLogsPage() {
  const [logs, setLogs] = useState<AuditLogEntry[]>([]);
  const [actionFilter, setActionFilter] = useState('');
  const [searchTerm, setSearchTerm] = useState('');
  const [isLoading, setIsLoading] = useState(true);
  const [errorMessage, setErrorMessage] = useState<string | null>(null);

  const loadLogs = useCallback(async () => {
    setIsLoading(true);
    setErrorMessage(null);
    try {
      const data = await fetchAdminAuditLogs({
        action: actionFilter,
        search: searchTerm,
      });
      setLogs(data);
    } catch (error) {
      setErrorMessage(extractApiErrorMessage(error));
    } finally {
      setIsLoading(false);
    }
  }, [actionFilter, searchTerm]);

  useEffect(() => {
    void loadLogs();
  }, [loadLogs]);

  return (
    <AdminLayout
      title="Audit Logs"
      subtitle="Chronological history of institution approvals, rejections, and user moderation actions."
    >
      <div className="mb-6 flex flex-col gap-3 md:flex-row md:items-center md:justify-between">
        <div className="flex flex-1 flex-col gap-3 sm:flex-row">
          <div className="relative flex-1 sm:max-w-xs">
            <Search className="pointer-events-none absolute top-1/2 left-3 h-4 w-4 -translate-y-1/2 text-slate-500" />
            <input
              type="search"
              value={searchTerm}
              onChange={(e) => setSearchTerm(e.target.value)}
              placeholder="Search actor, target, or details..."
              className="w-full rounded-xl border border-slate-800 bg-slate-900 py-2 pr-3.5 pl-9 text-sm text-white placeholder-slate-500 focus:border-purple-500 focus:outline-none"
            />
          </div>

          <select
            aria-label="Filter by audit action"
            value={actionFilter}
            onChange={(e) => setActionFilter(e.target.value)}
            className="rounded-xl border border-slate-800 bg-slate-900 px-3.5 py-2 text-sm text-slate-200 focus:border-purple-500 focus:outline-none"
          >
            {ACTION_OPTIONS.map((option) => (
              <option key={option || 'ALL'} value={option}>
                {option || 'All Actions'}
              </option>
            ))}
          </select>
        </div>

        <button
          type="button"
          onClick={() => void loadLogs()}
          disabled={isLoading}
          className="inline-flex items-center gap-2 rounded-lg border border-slate-700 bg-slate-800 px-3.5 py-2 text-xs font-medium text-slate-200 transition hover:bg-slate-700 disabled:opacity-60"
        >
          <RefreshCw className={`h-3.5 w-3.5 ${isLoading ? 'animate-spin' : ''}`} />
          Refresh
        </button>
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

      <div className="overflow-hidden rounded-2xl border border-slate-800 bg-slate-900/75 shadow-lg">
        {isLoading ? (
          <div className="flex items-center gap-2.5 p-8 text-sm text-slate-300">
            <Loader2 className="h-5 w-5 animate-spin text-purple-400" />
            <span>Loading audit logs...</span>
          </div>
        ) : logs.length === 0 ? (
          <div className="p-8 text-center text-sm text-slate-400">
            No audit records match the current filter.
          </div>
        ) : (
          <div className="overflow-x-auto">
            <table className="w-full text-left text-sm">
              <thead className="border-b border-slate-800 bg-slate-950/60 text-xs uppercase tracking-wider text-slate-400">
                <tr>
                  <th className="px-5 py-3.5">Timestamp</th>
                  <th className="px-5 py-3.5">Action</th>
                  <th className="px-5 py-3.5">Actor</th>
                  <th className="px-5 py-3.5">Target</th>
                  <th className="px-5 py-3.5">Details</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-800">
                {logs.map((entry) => (
                  <tr key={entry.id} className="hover:bg-slate-800/30">
                    <td className="px-5 py-4 font-mono text-xs whitespace-nowrap text-slate-300">
                      {formatTimestamp(entry.createdAt)}
                    </td>
                    <td className="px-5 py-4">
                      <span className="rounded bg-purple-500/15 px-2 py-0.5 font-mono text-[11px] font-semibold text-purple-300">
                        {entry.action}
                      </span>
                    </td>
                    <td className="px-5 py-4 font-mono text-xs text-slate-300">
                      {entry.actorEmail}
                    </td>
                    <td className="px-5 py-4 text-xs">
                      {entry.targetEmail ? (
                        <div className="flex flex-col items-start gap-1">
                          <span className="font-mono text-slate-200">
                            {entry.targetEmail}
                          </span>
                          {entry.targetRole && <RoleBadge role={entry.targetRole} />}
                        </div>
                      ) : (
                        <span className="text-slate-500">—</span>
                      )}
                    </td>
                    <td className="px-5 py-4 text-xs leading-relaxed text-slate-300">
                      {entry.details}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </div>
    </AdminLayout>
  );
}
