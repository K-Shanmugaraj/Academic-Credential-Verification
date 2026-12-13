import { useCallback, useEffect, useState } from 'react';
import {
  AlertCircle,
  ArrowRight,
  Building2,
  CheckCircle2,
  Clock,
  GraduationCap,
  Loader2,
  RefreshCw,
  ShieldCheck,
  XCircle,
} from 'lucide-react';
import { Link } from 'react-router-dom';
import { AdminLayout } from '../../components/AdminLayout';
import { extractApiErrorMessage, fetchAdminDashboard } from '../../services/api';
import type { AdminDashboardSummary } from '../../types/admin';
import { formatTimestamp } from '../../utils/format';

export function AdminOverviewPage() {
  const [summary, setSummary] = useState<AdminDashboardSummary | null>(null);
  const [isLoading, setIsLoading] = useState(true);
  const [errorMessage, setErrorMessage] = useState<string | null>(null);

  const loadSummary = useCallback(async () => {
    setIsLoading(true);
    setErrorMessage(null);
    try {
      const data = await fetchAdminDashboard();
      setSummary(data);
    } catch (error) {
      setErrorMessage(extractApiErrorMessage(error));
    } finally {
      setIsLoading(false);
    }
  }, []);

  useEffect(() => {
    void loadSummary();
  }, [loadSummary]);

  const cards = summary
    ? [
        {
          label: 'Total Students',
          value: summary.totalStudents,
          icon: GraduationCap,
          tone: 'text-emerald-300 bg-emerald-500/10',
        },
        {
          label: 'Total Verifiers',
          value: summary.totalVerifiers,
          icon: ShieldCheck,
          tone: 'text-sky-300 bg-sky-500/10',
        },
        {
          label: 'Total Institutions',
          value: summary.totalInstitutions,
          icon: Building2,
          tone: 'text-indigo-300 bg-indigo-500/10',
        },
        {
          label: 'Pending Requests',
          value: summary.pendingInstitutions,
          icon: Clock,
          tone: 'text-amber-300 bg-amber-500/10',
        },
        {
          label: 'Approved Institutions',
          value: summary.approvedInstitutions,
          icon: CheckCircle2,
          tone: 'text-emerald-300 bg-emerald-500/10',
        },
        {
          label: 'Rejected Institutions',
          value: summary.rejectedInstitutions,
          icon: XCircle,
          tone: 'text-rose-300 bg-rose-500/10',
        },
      ]
    : [];

  return (
    <AdminLayout
      title="Admin Overview"
      subtitle="Real-time platform metrics, institution onboarding queue, and recent audit activity."
    >
      <div className="mb-6 flex flex-wrap items-center justify-between gap-3">
        {summary && summary.pendingInstitutions > 0 ? (
          <Link
            to="/admin/institutions"
            className="inline-flex items-center gap-2 rounded-xl border border-amber-500/30 bg-amber-500/10 px-4 py-2 text-xs font-medium text-amber-200 transition hover:bg-amber-500/20"
          >
            <span>
              {summary.pendingInstitutions} pending institution{' '}
              {summary.pendingInstitutions === 1 ? 'request' : 'requests'} awaiting review
            </span>
            <ArrowRight className="h-3.5 w-3.5" />
          </Link>
        ) : (
          <div className="text-xs text-slate-400">
            {summary ? `Suspended accounts: ${summary.suspendedUsers}` : 'Loading metrics...'}
          </div>
        )}

        <button
          type="button"
          onClick={() => void loadSummary()}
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
          className="mb-6 flex items-start gap-2.5 rounded-xl border border-rose-500/30 bg-rose-950/40 p-4 text-sm text-rose-200"
        >
          <AlertCircle className="mt-0.5 h-4 w-4 shrink-0 text-rose-400" />
          <span>{errorMessage}</span>
        </div>
      )}

      {isLoading && !summary ? (
        <div className="flex items-center gap-2.5 py-12 text-sm text-slate-300">
          <Loader2 className="h-5 w-5 animate-spin text-purple-400" />
          <span>Loading dashboard statistics...</span>
        </div>
      ) : (
        summary && (
          <>
            <section className="mb-8 grid gap-4 sm:grid-cols-2 lg:grid-cols-3 xl:grid-cols-6">
              {cards.map(({ label, value, icon: Icon, tone }) => (
                <article
                  key={label}
                  className="rounded-2xl border border-slate-800 bg-slate-900/75 p-5 shadow-lg"
                >
                  <div className="flex items-center justify-between">
                    <span className="text-xs font-medium uppercase tracking-wider text-slate-400">
                      {label}
                    </span>
                    <div className={`rounded-xl p-2 ${tone}`}>
                      <Icon className="h-4 w-4" />
                    </div>
                  </div>
                  <div className="mt-3 text-3xl font-bold text-white">{value}</div>
                </article>
              ))}
            </section>

            <section className="rounded-2xl border border-slate-800 bg-slate-900/75 p-6 shadow-lg">
              <div className="mb-4 flex items-center justify-between">
                <h2 className="text-base font-semibold text-white">
                  Recent Administrative Activities
                </h2>
                <Link
                  to="/admin/audit-logs"
                  className="inline-flex items-center gap-1 text-xs font-medium text-purple-300 hover:text-purple-200"
                >
                  View all logs
                  <ArrowRight className="h-3.5 w-3.5" />
                </Link>
              </div>

              {summary.recentActivities.length === 0 ? (
                <p className="py-6 text-sm text-slate-400">
                  No administrative activities recorded yet.
                </p>
              ) : (
                <ul className="divide-y divide-slate-800">
                  {summary.recentActivities.map((activity) => (
                    <li
                      key={activity.id}
                      className="flex flex-col gap-1 py-3.5 sm:flex-row sm:items-center sm:justify-between"
                    >
                      <div>
                        <div className="flex flex-wrap items-center gap-2">
                          <span className="rounded bg-purple-500/15 px-2 py-0.5 font-mono text-[11px] font-semibold text-purple-300">
                            {activity.action}
                          </span>
                          <span className="text-sm text-slate-200">{activity.details}</span>
                        </div>
                        <div className="mt-1 text-xs text-slate-400">
                          Actor: <span className="font-mono">{activity.actorEmail}</span>
                          {activity.targetEmail && (
                            <>
                              {' '}
                              · Target: <span className="font-mono">{activity.targetEmail}</span>
                            </>
                          )}
                        </div>
                      </div>
                      <span className="shrink-0 font-mono text-xs text-slate-400">
                        {formatTimestamp(activity.createdAt)}
                      </span>
                    </li>
                  ))}
                </ul>
              )}
            </section>
          </>
        )
      )}
    </AdminLayout>
  );
}
