import { useCallback, useEffect, useState } from 'react';
import {
  AlertCircle,
  CheckCircle2,
  Clock,
  Copy,
  GraduationCap,
  QrCode,
  RefreshCw,
  Share2,
  ShieldCheck,
  X,
  XCircle,
} from 'lucide-react';
import { QRCodeSVG } from 'qrcode.react';
import { ConfirmDialog } from '../components/ConfirmDialog';
import { Navbar } from '../components/Navbar';
import {
  approveStudentDisclosureRequest,
  createCredentialShareLink,
  extractApiErrorMessage,
  fetchStudentDashboard,
  fetchStudentDisclosureRequests,
  fetchStudentShareLinks,
  rejectStudentDisclosureRequest,
  revokeStudentShareLink,
} from '../services/api';
import type { StudentDashboardData } from '../types/credential';
import {
  CLAIM_LABELS,
  type DisclosureRequestRecord,
  type DisclosureRequestStatus,
  type ShareLinkRecord,
} from '../types/disclosure';
import { formatTimestamp } from '../utils/format';

const REQUEST_STATUS_STYLES: Record<DisclosureRequestStatus, string> = {
  PENDING: 'border-amber-500/30 bg-amber-500/10 text-amber-300',
  APPROVED: 'border-emerald-500/30 bg-emerald-500/10 text-emerald-300',
  REJECTED: 'border-rose-500/30 bg-rose-500/10 text-rose-300',
  EXPIRED: 'border-slate-500/40 bg-slate-700/40 text-slate-300',
};

type PendingConsentDecision =
  | { type: 'APPROVE'; request: DisclosureRequestRecord }
  | { type: 'REJECT'; request: DisclosureRequestRecord }
  | null;

export function StudentDashboardPage() {
  const [dashboard, setDashboard] = useState<StudentDashboardData | null>(null);
  const [requests, setRequests] = useState<DisclosureRequestRecord[]>([]);
  const [shareLinks, setShareLinks] = useState<ShareLinkRecord[]>([]);
  const [activeShareLink, setActiveShareLink] = useState<ShareLinkRecord | null>(null);
  const [isCreatingShare, setIsCreatingShare] = useState(false);
  const [isLoading, setIsLoading] = useState(true);
  const [errorMessage, setErrorMessage] = useState<string | null>(null);
  const [successMessage, setSuccessMessage] = useState<string | null>(null);
  const [copiedId, setCopiedId] = useState<string | null>(null);

  const [consentHoursById, setConsentHoursById] = useState<Record<number, number>>({});
  const [pendingDecision, setPendingDecision] = useState<PendingConsentDecision>(null);
  const [isMutating, setIsMutating] = useState(false);

  const loadAll = useCallback(async () => {
    setIsLoading(true);
    setErrorMessage(null);
    try {
      const [dashboardData, requestData, shareData] = await Promise.all([
        fetchStudentDashboard(),
        fetchStudentDisclosureRequests(),
        fetchStudentShareLinks(),
      ]);
      setDashboard(dashboardData);
      setRequests(requestData);
      setShareLinks(shareData);
    } catch (error) {
      setErrorMessage(extractApiErrorMessage(error));
    } finally {
      setIsLoading(false);
    }
  }, []);

  useEffect(() => {
    void loadAll();
  }, [loadAll]);

  async function handleCopyCredentialId(credentialId: string) {
    try {
      await navigator.clipboard.writeText(credentialId);
      setCopiedId(credentialId);
      setTimeout(() => setCopiedId(null), 2000);
    } catch {
      // Ignore clipboard failures in restricted environments
    }
  }

  async function handleCreateShareLink(credentialId: string) {
    setIsCreatingShare(true);
    setErrorMessage(null);
    try {
      const created = await createCredentialShareLink(credentialId, 24);
      setActiveShareLink(created);
      await loadAll();
    } catch (error) {
      setErrorMessage(extractApiErrorMessage(error));
    } finally {
      setIsCreatingShare(false);
    }
  }

  async function handleRevokeShareLink(id: number) {
    setErrorMessage(null);
    setSuccessMessage(null);
    try {
      await revokeStudentShareLink(id);
      setSuccessMessage('Share link revoked. It can no longer be resolved by verifiers.');
      await loadAll();
    } catch (error) {
      setErrorMessage(extractApiErrorMessage(error));
    }
  }

  async function handleConfirmDecision(reason?: string) {
    if (!pendingDecision) {
      return;
    }

    setIsMutating(true);
    setErrorMessage(null);
    setSuccessMessage(null);

    try {
      if (pendingDecision.type === 'APPROVE') {
        const hours = consentHoursById[pendingDecision.request.id] ?? 24;
        const updated = await approveStudentDisclosureRequest(
          pendingDecision.request.id,
          hours
        );
        setSuccessMessage(
          `Approved selective disclosure ${updated.requestCode}. Only the requested claims were shared.`
        );
      } else {
        const updated = await rejectStudentDisclosureRequest(
          pendingDecision.request.id,
          reason
        );
        setSuccessMessage(
          `Rejected disclosure request ${updated.requestCode}. No credential claims were disclosed.`
        );
      }
      setPendingDecision(null);
      await loadAll();
    } catch (error) {
      setErrorMessage(extractApiErrorMessage(error));
      setPendingDecision(null);
    } finally {
      setIsMutating(false);
    }
  }

  const pendingRequestCount = requests.filter((r) => r.status === 'PENDING').length;

  return (
    <div className="relative min-h-screen bg-[#040a12] text-slate-100">
      <div
        aria-hidden="true"
        className="pointer-events-none fixed inset-0 bg-[radial-gradient(circle_at_10%_12%,rgba(16,185,129,0.08),transparent_40%),radial-gradient(circle_at_90%_15%,rgba(34,211,238,0.06),transparent_40%)]"
      />
      <Navbar />

      <div className="relative z-10 mx-auto w-[92%] max-w-[1500px] py-8 md:py-10">
        <header className="mb-8 flex flex-col gap-5 rounded-2xl border border-slate-800/90 bg-[#081322]/90 p-6 sm:flex-row sm:items-center sm:justify-between sm:p-7">
          <div className="flex items-start gap-4">
            <div className="flex h-12 w-12 shrink-0 items-center justify-center rounded-xl border border-emerald-500/30 bg-emerald-500/10 text-emerald-400">
              <GraduationCap className="h-6 w-6" />
            </div>
            <div>
              <h1 className="text-2xl font-bold tracking-tight text-white sm:text-3xl lg:text-4xl">
                Student Credential Wallet
              </h1>
              <p className="mt-1.5 text-sm text-slate-300 sm:text-base">
                View your issued academic credentials, generate QR share links, and manage
                privacy-preserving disclosure consent.
              </p>
            </div>
          </div>

          <button
            type="button"
            onClick={() => void loadAll()}
            disabled={isLoading}
            className="inline-flex shrink-0 items-center gap-2 rounded-xl border border-slate-700 bg-slate-900/90 px-4 py-2.5 text-sm font-medium text-slate-200 transition hover:border-emerald-500/40 hover:bg-slate-800 hover:text-white disabled:opacity-60"
          >
            <RefreshCw className={`h-4 w-4 ${isLoading ? 'animate-spin' : ''}`} />
            Refresh Wallet
          </button>
        </header>

        {errorMessage && (
          <div
            role="alert"
            className="mb-6 flex items-start gap-2.5 rounded-xl border border-rose-500/30 bg-rose-950/40 p-4 text-sm text-rose-200"
          >
            <AlertCircle className="mt-0.5 h-4 w-4 shrink-0 text-rose-400" />
            <span>{errorMessage}</span>
          </div>
        )}

        {successMessage && (
          <div
            role="status"
            className="mb-6 flex items-start gap-2.5 rounded-xl border border-emerald-500/30 bg-emerald-950/40 p-4 text-sm text-emerald-200"
          >
            <CheckCircle2 className="mt-0.5 h-4 w-4 shrink-0 text-emerald-400" />
            <span>{successMessage}</span>
          </div>
        )}

        {isLoading && !dashboard ? (
          <div className="space-y-6">
            <div className="grid gap-5 sm:grid-cols-3">
              {[0, 1, 2].map((i) => (
                <div
                  key={i}
                  className="h-28 animate-pulse rounded-2xl border border-slate-800/80 bg-[#081322]/70 p-6"
                />
              ))}
            </div>
            <div className="h-64 animate-pulse rounded-2xl border border-slate-800/80 bg-[#081322]/70 p-6" />
          </div>
        ) : (
          dashboard && (
            <>
              <section className="mb-10 grid gap-5 sm:grid-cols-3">
                <article className="rounded-2xl border border-slate-800/90 bg-[#081322]/90 p-6 transition hover:border-slate-700">
                  <span className="text-xs font-semibold uppercase tracking-wider text-slate-400">
                    Total Credentials
                  </span>
                  <div className="mt-2.5 text-4xl font-bold tracking-tight text-white">
                    {dashboard.totalCredentials}
                  </div>
                  <p className="mt-1 text-sm text-slate-400">Issued to your academic wallet</p>
                </article>

                <article className="rounded-2xl border border-slate-800/90 bg-[#081322]/90 p-6 transition hover:border-emerald-500/30">
                  <span className="text-xs font-semibold uppercase tracking-wider text-slate-400">
                    Verified Credentials
                  </span>
                  <div className="mt-2.5 text-4xl font-bold tracking-tight text-emerald-400">
                    {dashboard.verifiedCredentials}
                  </div>
                  <p className="mt-1 text-sm text-slate-400">Valid Ed25519 issuer signatures</p>
                </article>

                <article className="rounded-2xl border border-slate-800/90 bg-[#081322]/90 p-6 transition hover:border-amber-500/30">
                  <span className="text-xs font-semibold uppercase tracking-wider text-slate-400">
                    Pending Consent Requests
                  </span>
                  <div className="mt-2.5 text-4xl font-bold tracking-tight text-amber-300">
                    {pendingRequestCount}
                  </div>
                  <p className="mt-1 text-sm text-slate-400">Awaiting your approval decision</p>
                </article>
              </section>

              <section className="mb-10 space-y-4">
                <div className="flex items-center justify-between">
                  <h2 className="text-base font-semibold text-white">
                    Incoming Verification &amp; Consent Requests
                  </h2>
                </div>

                {requests.length === 0 ? (
                  <div className="rounded-2xl border border-slate-800 bg-slate-900/60 p-6 text-center text-sm text-slate-400">
                    No verifier disclosure requests have been received yet.
                  </div>
                ) : (
                  <div className="space-y-4">
                    {requests.map((req) => (
                      <article
                        key={req.id}
                        className="rounded-2xl border border-slate-800 bg-slate-900/80 p-5 shadow-lg"
                      >
                        <div className="flex flex-col gap-3 sm:flex-row sm:items-start sm:justify-between">
                          <div>
                            <div className="flex flex-wrap items-center gap-2">
                              <span className="font-mono text-xs font-semibold text-sky-300">
                                {req.requestCode}
                              </span>
                              <span
                                className={`inline-flex items-center rounded-full border px-2.5 py-0.5 font-mono text-[11px] font-medium ${
                                  REQUEST_STATUS_STYLES[req.status]
                                }`}
                              >
                                {req.status}
                              </span>
                              <span className="font-mono text-xs text-slate-400">
                                Credential: {req.credentialId}
                              </span>
                            </div>

                            <h3 className="mt-2 text-sm font-semibold text-white">
                              {req.verifierName}
                              {req.verifierOrganization ? ` (${req.verifierOrganization})` : ''}
                            </h3>
                            <p className="font-mono text-xs text-slate-400">
                              {req.verifierEmail}
                            </p>
                            <p className="mt-2 text-xs text-slate-300">
                              <span className="font-medium text-slate-400">Purpose:</span>{' '}
                              {req.purpose}
                            </p>
                          </div>

                          <div className="text-right font-mono text-[11px] text-slate-400">
                            <div className="inline-flex items-center gap-1">
                              <Clock className="h-3.5 w-3.5" />
                              Expires: {formatTimestamp(req.expiresAt)}
                            </div>
                            {req.consentExpiresAt && (
                              <div className="mt-1 text-emerald-300">
                                Consent until: {formatTimestamp(req.consentExpiresAt)}
                              </div>
                            )}
                          </div>
                        </div>

                        <div className="mt-4 border-t border-slate-800 pt-3">
                          <span className="mb-2 block text-[11px] font-medium uppercase tracking-wider text-slate-400">
                            Requested Claims (Only these fields will be disclosed if approved)
                          </span>
                          <div className="flex flex-wrap gap-2">
                            {req.requestedClaims.map((claim) => (
                              <span
                                key={claim}
                                className="rounded-lg border border-sky-500/30 bg-sky-500/10 px-2.5 py-1 text-xs font-medium text-sky-200"
                              >
                                {CLAIM_LABELS[claim] || claim}
                              </span>
                            ))}
                          </div>
                        </div>

                        {req.status === 'PENDING' && (
                          <div className="mt-4 flex flex-col gap-3 border-t border-slate-800 pt-4 sm:flex-row sm:items-center sm:justify-between">
                            <div className="flex items-center gap-2 text-xs">
                              <label
                                htmlFor={`consent-hours-${req.id}`}
                                className="text-slate-400"
                              >
                                Consent validity:
                              </label>
                              <select
                                id={`consent-hours-${req.id}`}
                                value={consentHoursById[req.id] ?? 24}
                                onChange={(e) =>
                                  setConsentHoursById((prev) => ({
                                    ...prev,
                                    [req.id]: Number(e.target.value),
                                  }))
                                }
                                className="rounded-lg border border-slate-700 bg-slate-950 px-2.5 py-1 text-xs text-slate-200 focus:border-emerald-500 focus:outline-none"
                              >
                                <option value={1}>1 hour</option>
                                <option value={24}>24 hours</option>
                                <option value={168}>7 days</option>
                                <option value={720}>30 days</option>
                              </select>
                            </div>

                            <div className="flex items-center gap-2">
                              <button
                                type="button"
                                onClick={() =>
                                  setPendingDecision({ type: 'REJECT', request: req })
                                }
                                className="inline-flex items-center gap-1.5 rounded-lg border border-rose-500/40 bg-rose-500/10 px-3.5 py-1.5 text-xs font-semibold text-rose-200 transition hover:bg-rose-500/20"
                              >
                                <XCircle className="h-3.5 w-3.5" />
                                Reject
                              </button>
                              <button
                                type="button"
                                onClick={() =>
                                  setPendingDecision({ type: 'APPROVE', request: req })
                                }
                                className="inline-flex items-center gap-1.5 rounded-lg bg-emerald-500 px-3.5 py-1.5 text-xs font-semibold text-slate-950 transition hover:bg-emerald-400"
                              >
                                <CheckCircle2 className="h-3.5 w-3.5" />
                                Approve Selective Disclosure
                              </button>
                            </div>
                          </div>
                        )}
                      </article>
                    ))}
                  </div>
                )}
              </section>

              <section className="space-y-4">
                <h2 className="text-base font-semibold text-white">Issued Credentials</h2>

                {dashboard.credentials.length === 0 ? (
                  <div className="rounded-2xl border border-slate-800 bg-slate-900/60 p-8 text-center text-sm text-slate-400">
                    No academic credentials have been issued to your account yet.
                  </div>
                ) : (
                  <div className="grid gap-5 md:grid-cols-2 xl:grid-cols-3">
                    {dashboard.credentials.map((cred) => (
                      <article
                        key={cred.credentialId}
                        className="rounded-2xl border border-slate-800 bg-slate-900/80 p-6 shadow-lg"
                      >
                        <div className="mb-4 flex items-start justify-between gap-3">
                          <div>
                            <div className="flex items-center gap-2">
                              <span className="font-mono text-xs font-semibold text-emerald-300">
                                {cred.credentialId}
                              </span>
                              <button
                                type="button"
                                onClick={() => void handleCopyCredentialId(cred.credentialId)}
                                title="Copy Credential ID"
                                className="rounded p-1 text-slate-400 hover:bg-slate-800 hover:text-white"
                              >
                                <Copy className="h-3.5 w-3.5" />
                              </button>
                              {copiedId === cred.credentialId && (
                                <span className="text-[11px] text-emerald-400">Copied</span>
                              )}
                            </div>
                            <h3 className="mt-1 text-lg font-semibold text-white">{cred.degree}</h3>
                            <p className="text-xs text-slate-400">{cred.institutionName}</p>
                          </div>

                          <span
                            className={`inline-flex items-center gap-1 rounded-full border px-2.5 py-0.5 font-mono text-[11px] ${
                              cred.status === 'REVOKED'
                                ? 'border-rose-500/40 bg-rose-500/15 text-rose-300'
                                : cred.cryptographicallyVerified
                                  ? 'border-emerald-500/30 bg-emerald-500/10 text-emerald-300'
                                  : 'border-rose-500/30 bg-rose-500/10 text-rose-300'
                            }`}
                          >
                            {cred.status === 'REVOKED' ? (
                              <XCircle className="h-3 w-3" />
                            ) : cred.cryptographicallyVerified ? (
                              <CheckCircle2 className="h-3 w-3" />
                            ) : (
                              <AlertCircle className="h-3 w-3" />
                            )}
                            {cred.status === 'REVOKED'
                              ? 'REVOKED'
                              : cred.cryptographicallyVerified
                                ? 'ACTIVE · Verified'
                                : 'Unverified'}
                          </span>
                        </div>

                        <dl className="grid grid-cols-2 gap-3 border-t border-slate-800 pt-4 text-xs">
                          <div>
                            <dt className="text-slate-400">Department</dt>
                            <dd className="font-medium text-slate-200">{cred.department}</dd>
                          </div>
                          <div>
                            <dt className="text-slate-400">Registration No.</dt>
                            <dd className="font-mono text-slate-200">{cred.registrationNumber}</dd>
                          </div>
                          <div>
                            <dt className="text-slate-400">Graduation Year</dt>
                            <dd className="font-medium text-slate-200">{cred.graduationYear}</dd>
                          </div>
                          <div>
                            <dt className="text-slate-400">CGPA</dt>
                            <dd className="font-medium text-slate-200">{cred.cgpa}</dd>
                          </div>
                          <div>
                            <dt className="text-slate-400">Issue Date</dt>
                            <dd className="font-mono text-slate-200">{cred.issueDate}</dd>
                          </div>
                          <div>
                            <dt className="text-slate-400">Recorded At</dt>
                            <dd className="font-mono text-slate-300">
                              {formatTimestamp(cred.createdAt)}
                            </dd>
                          </div>
                        </dl>

                        <div className="mt-4 rounded-xl border border-slate-800 bg-slate-950/70 p-3 text-[11px] text-slate-400">
                          <div className="flex items-center gap-1.5 font-medium text-slate-300">
                            <ShieldCheck className="h-3.5 w-3.5 text-emerald-400" />
                            <span>{cred.verificationNote}</span>
                          </div>
                          {cred.status === 'REVOKED' && cred.revocationReason && (
                            <div className="mt-1 text-rose-300">
                              Revocation reason: {cred.revocationReason}
                            </div>
                          )}
                          <div className="mt-1 truncate font-mono text-[10px] text-slate-500">
                            SHA-256: {cred.payloadHash}
                          </div>
                        </div>

                        {cred.status === 'ISSUED' && (
                          <div className="mt-4 flex justify-end">
                            <button
                              type="button"
                              disabled={isCreatingShare}
                              onClick={() => void handleCreateShareLink(cred.credentialId)}
                              className="inline-flex items-center gap-1.5 rounded-lg border border-sky-500/30 bg-sky-500/10 px-3 py-1.5 text-xs font-semibold text-sky-200 transition hover:bg-sky-500/20 disabled:opacity-60"
                            >
                              <QrCode className="h-3.5 w-3.5" />
                              Share via QR / Link
                            </button>
                          </div>
                        )}
                      </article>
                    ))}
                  </div>
                )}
              </section>

              <section className="mt-10 space-y-4">
                <div className="flex items-center gap-2">
                  <Share2 className="h-5 w-5 text-sky-400" />
                  <h2 className="text-base font-semibold text-white">Sharing History</h2>
                </div>

                {shareLinks.length === 0 ? (
                  <div className="rounded-2xl border border-slate-800 bg-slate-900/60 p-6 text-center text-sm text-slate-400">
                    No QR or share links generated yet.
                  </div>
                ) : (
                  <div className="overflow-x-auto rounded-2xl border border-slate-800 bg-slate-900/75">
                    <table className="w-full text-left text-xs">
                      <thead className="border-b border-slate-800 bg-slate-950/60 uppercase tracking-wider text-slate-400">
                        <tr>
                          <th className="px-4 py-3">Credential</th>
                          <th className="px-4 py-3">Status</th>
                          <th className="px-4 py-3">Expires</th>
                          <th className="px-4 py-3">Scans</th>
                          <th className="px-4 py-3 text-right">Action</th>
                        </tr>
                      </thead>
                      <tbody className="divide-y divide-slate-800">
                        {shareLinks.map((link) => (
                          <tr key={link.id}>
                            <td className="px-4 py-3">
                              <div className="font-mono font-semibold text-emerald-300">
                                {link.credentialId}
                              </div>
                              <div className="text-slate-400">{link.degree}</div>
                            </td>
                            <td className="px-4 py-3">
                              <span
                                className={`rounded-full border px-2 py-0.5 font-mono text-[10px] ${
                                  link.active
                                    ? 'border-emerald-500/30 bg-emerald-500/10 text-emerald-300'
                                    : 'border-rose-500/30 bg-rose-500/10 text-rose-300'
                                }`}
                              >
                                {link.revoked ? 'REVOKED' : link.active ? 'ACTIVE' : 'EXPIRED'}
                              </span>
                            </td>
                            <td className="px-4 py-3 font-mono text-slate-300">
                              {formatTimestamp(link.expiresAt)}
                            </td>
                            <td className="px-4 py-3 font-mono text-slate-300">
                              {link.accessCount}
                            </td>
                            <td className="px-4 py-3 text-right">
                              {link.active && (
                                <div className="inline-flex items-center gap-2">
                                  <button
                                    type="button"
                                    onClick={() => setActiveShareLink(link)}
                                    className="rounded-lg border border-sky-500/30 bg-sky-500/10 px-2.5 py-1 font-medium text-sky-200 hover:bg-sky-500/20"
                                  >
                                    View QR
                                  </button>
                                  <button
                                    type="button"
                                    onClick={() => void handleRevokeShareLink(link.id)}
                                    className="rounded-lg border border-rose-500/30 bg-rose-500/10 px-2.5 py-1 font-medium text-rose-200 hover:bg-rose-500/20"
                                  >
                                    Revoke
                                  </button>
                                </div>
                              )}
                            </td>
                          </tr>
                        ))}
                      </tbody>
                    </table>
                  </div>
                )}
              </section>
            </>
          )
        )}
      </div>

      {activeShareLink && (
        <div
          role="dialog"
          aria-modal="true"
          className="fixed inset-0 z-50 flex items-center justify-center bg-slate-950/80 p-4 backdrop-blur-sm"
        >
          <div className="w-full max-w-sm rounded-2xl border border-slate-800 bg-slate-900 p-6 text-center shadow-2xl">
            <div className="mb-3 flex items-center justify-between">
              <h3 className="text-base font-semibold text-white">Share Credential via QR</h3>
              <button
                type="button"
                onClick={() => setActiveShareLink(null)}
                className="rounded-lg p-1 text-slate-400 hover:bg-slate-800 hover:text-white"
              >
                <X className="h-4 w-4" />
              </button>
            </div>
            <p className="mb-4 text-xs text-slate-400">
              Contains only an expiring verification reference—never your private keys or
              undisclosed claims.
            </p>
            <div className="mx-auto mb-4 inline-block rounded-xl bg-white p-3">
              <QRCodeSVG
                value={`${window.location.origin}/verifier/dashboard?shareToken=${activeShareLink.shareToken}`}
                size={180}
              />
            </div>
            <div className="mb-3 rounded-lg border border-slate-800 bg-slate-950 p-2 font-mono text-[11px] break-all text-sky-300">
              {`${window.location.origin}/verifier/dashboard?shareToken=${activeShareLink.shareToken}`}
            </div>
            <p className="text-[11px] text-slate-400">
              Expires: {formatTimestamp(activeShareLink.expiresAt)}
            </p>
          </div>
        </div>
      )}

      <ConfirmDialog
        open={pendingDecision !== null}
        title={
          pendingDecision?.type === 'APPROVE'
            ? 'Approve Selective Disclosure'
            : 'Reject Disclosure Request'
        }
        description={
          pendingDecision?.type === 'APPROVE'
            ? `Share ONLY the ${pendingDecision.request.requestedClaims.length} requested claim(s) from ${pendingDecision.request.credentialId} with ${pendingDecision.request.verifierName}? Undisclosed fields remain hidden.`
            : `Decline ${pendingDecision?.request.verifierName}'s request for ${pendingDecision?.request.credentialId}? No credential claims will be disclosed.`
        }
        confirmLabel={
          pendingDecision?.type === 'APPROVE' ? 'Confirm Approval' : 'Confirm Rejection'
        }
        variant={pendingDecision?.type === 'REJECT' ? 'danger' : 'primary'}
        showReasonInput={pendingDecision?.type === 'REJECT'}
        reasonLabel="Rejection Reason (optional)"
        isSubmitting={isMutating}
        onCancel={() => setPendingDecision(null)}
        onConfirm={handleConfirmDecision}
      />
    </div>
  );
}
