import { useCallback, useEffect, useState, type FormEvent } from 'react';
import {
  AlertCircle,
  CheckCircle2,
  Loader2,
  PlusCircle,
  QrCode,
  RefreshCw,
  ShieldCheck,
} from 'lucide-react';
import { useSearchParams } from 'react-router-dom';
import { Navbar } from '../components/Navbar';
import {
  createVerifierDisclosureRequest,
  extractApiErrorMessage,
  fetchVerifierDashboard,
  resolveVerifierShareLink,
  verifyDisclosurePresentation,
} from '../services/api';
import {
  CLAIM_LABELS,
  CLAIM_OPTIONS,
  type CredentialClaim,
  type DisclosureRequestStatus,
  type DisclosureVerificationResult,
  type VerifierDashboardData,
} from '../types/disclosure';
import { formatTimestamp } from '../utils/format';

const STATUS_BADGE_STYLES: Record<DisclosureRequestStatus, string> = {
  PENDING: 'border-amber-500/30 bg-amber-500/10 text-amber-300',
  APPROVED: 'border-emerald-500/30 bg-emerald-500/10 text-emerald-300',
  REJECTED: 'border-rose-500/30 bg-rose-500/10 text-rose-300',
  EXPIRED: 'border-slate-500/40 bg-slate-700/40 text-slate-300',
};

export function VerifierDashboardPage() {
  const [dashboard, setDashboard] = useState<VerifierDashboardData | null>(null);
  const [isLoading, setIsLoading] = useState(true);
  const [errorMessage, setErrorMessage] = useState<string | null>(null);
  const [successMessage, setSuccessMessage] = useState<string | null>(null);

  // New request form & QR share token resolution
  const [searchParams] = useSearchParams();
  const [shareTokenInput, setShareTokenInput] = useState(searchParams.get('shareToken') || '');
  const [isResolvingShare, setIsResolvingShare] = useState(false);
  const [credentialId, setCredentialId] = useState('');
  const [selectedClaims, setSelectedClaims] = useState<CredentialClaim[]>([
    'DEGREE',
    'DEPARTMENT',
    'GRADUATION_YEAR',
  ]);
  const [purpose, setPurpose] = useState('');
  const [expiryHours, setExpiryHours] = useState(24);
  const [isSubmitting, setIsSubmitting] = useState(false);

  // Verification results keyed by request ID
  const [verifyingId, setVerifyingId] = useState<number | null>(null);
  const [verificationById, setVerificationById] = useState<
    Record<number, DisclosureVerificationResult>
  >({});

  const loadDashboard = useCallback(async () => {
    setIsLoading(true);
    setErrorMessage(null);
    try {
      const data = await fetchVerifierDashboard();
      setDashboard(data);
    } catch (error) {
      setErrorMessage(extractApiErrorMessage(error));
    } finally {
      setIsLoading(false);
    }
  }, []);

  useEffect(() => {
    void loadDashboard();
  }, [loadDashboard]);

  const handleResolveShareToken = useCallback(async (rawInput: string) => {
    const trimmed = rawInput.trim();
    if (!trimmed) {
      return;
    }
    const token = trimmed.includes('shareToken=')
      ? trimmed.split('shareToken=')[1].split('&')[0]
      : trimmed;

    setIsResolvingShare(true);
    setErrorMessage(null);
    setSuccessMessage(null);
    try {
      const resolved = await resolveVerifierShareLink(token);
      setCredentialId(resolved.credentialId);
      setSuccessMessage(
        `Resolved share link for ${resolved.credentialId} (${resolved.institutionName}). Select claims below to request student consent.`
      );
    } catch (error) {
      setErrorMessage(extractApiErrorMessage(error));
    } finally {
      setIsResolvingShare(false);
    }
  }, []);

  useEffect(() => {
    const initialToken = searchParams.get('shareToken');
    if (initialToken) {
      void handleResolveShareToken(initialToken);
    }
  }, [searchParams, handleResolveShareToken]);

  function toggleClaim(claim: CredentialClaim) {
    setSelectedClaims((prev) =>
      prev.includes(claim) ? prev.filter((item) => item !== claim) : [...prev, claim]
    );
  }

  async function handleCreateRequest(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setErrorMessage(null);
    setSuccessMessage(null);

    if (selectedClaims.length === 0) {
      setErrorMessage('Select at least one academic claim to request.');
      return;
    }

    setIsSubmitting(true);
    try {
      const created = await createVerifierDisclosureRequest({
        credentialId: credentialId.trim(),
        requestedClaims: selectedClaims,
        purpose: purpose.trim(),
        expiryHours,
      });
      setSuccessMessage(
        `Sent selective disclosure request ${created.requestCode} for ${created.credentialId}.`
      );
      setCredentialId('');
      setPurpose('');
      await loadDashboard();
    } catch (error) {
      setErrorMessage(extractApiErrorMessage(error));
    } finally {
      setIsSubmitting(false);
    }
  }

  async function handleVerify(requestId: number) {
    setVerifyingId(requestId);
    setErrorMessage(null);
    try {
      const result = await verifyDisclosurePresentation(requestId);
      setVerificationById((prev) => ({ ...prev, [requestId]: result }));
      await loadDashboard();
    } catch (error) {
      setErrorMessage(extractApiErrorMessage(error));
    } finally {
      setVerifyingId(null);
    }
  }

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
            <div className="flex h-12 w-12 shrink-0 items-center justify-center rounded-xl border border-cyan-500/30 bg-cyan-500/10 text-cyan-400">
              <ShieldCheck className="h-6 w-6" />
            </div>
            <div>
              <h1 className="text-2xl font-bold tracking-tight text-white sm:text-3xl lg:text-4xl">
                Verifier Portal Dashboard
              </h1>
              <p className="mt-1.5 text-sm text-slate-300 sm:text-base">
                Resolve QR share links, request selective academic claims, and cryptographically
                verify Ed25519 SD-JWT presentations.
              </p>
            </div>
          </div>

          <button
            type="button"
            onClick={() => void loadDashboard()}
            disabled={isLoading}
            className="inline-flex shrink-0 items-center gap-2 rounded-xl border border-slate-700 bg-slate-900/90 px-4 py-2.5 text-sm font-medium text-slate-200 transition hover:border-cyan-500/40 hover:bg-slate-800 hover:text-white disabled:opacity-60"
          >
            <RefreshCw className={`h-4 w-4 ${isLoading ? 'animate-spin' : ''}`} />
            Refresh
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

        {dashboard && (
          <section className="mb-10 grid gap-4 sm:grid-cols-2 lg:grid-cols-5">
            <article className="rounded-2xl border border-slate-800/90 bg-[#081322]/90 p-5 transition hover:border-slate-700">
              <span className="text-xs font-semibold uppercase tracking-wider text-slate-400">
                Total Requests
              </span>
              <div className="mt-2 text-3xl font-bold tracking-tight text-white">
                {dashboard.totalRequests}
              </div>
            </article>
            <article className="rounded-2xl border border-slate-800/90 bg-[#081322]/90 p-5 transition hover:border-amber-500/30">
              <span className="text-xs font-semibold uppercase tracking-wider text-slate-400">
                Pending
              </span>
              <div className="mt-2 text-3xl font-bold tracking-tight text-amber-300">
                {dashboard.pendingRequests}
              </div>
            </article>
            <article className="rounded-2xl border border-slate-800/90 bg-[#081322]/90 p-5 transition hover:border-emerald-500/30">
              <span className="text-xs font-semibold uppercase tracking-wider text-slate-400">
                Approved
              </span>
              <div className="mt-2 text-3xl font-bold tracking-tight text-emerald-400">
                {dashboard.approvedRequests}
              </div>
            </article>
            <article className="rounded-2xl border border-slate-800/90 bg-[#081322]/90 p-5 transition hover:border-rose-500/30">
              <span className="text-xs font-semibold uppercase tracking-wider text-slate-400">
                Rejected
              </span>
              <div className="mt-2 text-3xl font-bold tracking-tight text-rose-400">
                {dashboard.rejectedRequests}
              </div>
            </article>
            <article className="rounded-2xl border border-slate-800/90 bg-[#081322]/90 p-5 transition hover:border-slate-700">
              <span className="text-xs font-semibold uppercase tracking-wider text-slate-400">
                Expired
              </span>
              <div className="mt-2 text-3xl font-bold tracking-tight text-slate-300">
                {dashboard.expiredRequests}
              </div>
            </article>
          </section>
        )}

        <div className="grid gap-8 xl:grid-cols-12 xl:items-start">
          <section className="rounded-2xl border border-slate-800 bg-slate-900/80 p-6 shadow-xl xl:col-span-5">
          <div className="mb-4 flex items-center gap-2">
            <PlusCircle className="h-5 w-5 text-sky-400" />
            <h2 className="text-lg font-semibold text-white">
              Request Selective Credential Disclosure
            </h2>
          </div>

          <div className="mb-5 rounded-xl border border-slate-800 bg-slate-950/70 p-4">
            <label
              htmlFor="verifier-share-token"
              className="mb-2 flex items-center gap-1.5 text-xs font-medium text-slate-300"
            >
              <QrCode className="h-4 w-4 text-sky-400" />
              Scan / Paste Student Share Link or Token (Optional)
            </label>
            <div className="flex flex-col gap-2 sm:flex-row">
              <input
                id="verifier-share-token"
                type="text"
                value={shareTokenInput}
                onChange={(e) => setShareTokenInput(e.target.value)}
                placeholder="Paste share URL or token..."
                className="flex-1 rounded-lg border border-slate-700 bg-slate-900 px-3 py-2 font-mono text-xs text-white placeholder-slate-500 focus:border-sky-500 focus:outline-none"
              />
              <button
                type="button"
                disabled={isResolvingShare || !shareTokenInput.trim()}
                onClick={() => void handleResolveShareToken(shareTokenInput)}
                className="inline-flex items-center justify-center gap-1.5 rounded-lg border border-sky-500/40 bg-sky-500/15 px-4 py-2 text-xs font-semibold text-sky-200 transition hover:bg-sky-500/25 disabled:opacity-50"
              >
                {isResolvingShare && <Loader2 className="h-3.5 w-3.5 animate-spin" />}
                Resolve Reference
              </button>
            </div>
          </div>

          <form onSubmit={handleCreateRequest} className="space-y-4">
            <div className="grid gap-4 sm:grid-cols-2">
              <div>
                <label
                  htmlFor="verifier-cred-id"
                  className="mb-1 block text-xs font-medium text-slate-300"
                >
                  Credential ID *
                </label>
                <input
                  id="verifier-cred-id"
                  type="text"
                  required
                  value={credentialId}
                  onChange={(e) => setCredentialId(e.target.value)}
                  placeholder="ACVS-2026-XXXXXXXX"
                  className="w-full rounded-lg border border-slate-700 bg-slate-950 px-3.5 py-2 text-sm font-mono text-white focus:border-sky-500 focus:outline-none"
                />
              </div>

              <div>
                <label
                  htmlFor="verifier-expiry"
                  className="mb-1 block text-xs font-medium text-slate-300"
                >
                  Request Expiry
                </label>
                <select
                  id="verifier-expiry"
                  value={expiryHours}
                  onChange={(e) => setExpiryHours(Number(e.target.value))}
                  className="w-full rounded-lg border border-slate-700 bg-slate-950 px-3.5 py-2 text-sm text-slate-200 focus:border-sky-500 focus:outline-none"
                >
                  <option value={1}>1 hour</option>
                  <option value={24}>24 hours</option>
                  <option value={168}>7 days</option>
                  <option value={720}>30 days</option>
                </select>
              </div>
            </div>

            <div>
              <span className="mb-2 block text-xs font-medium text-slate-300">
                Select Claims to Request *
              </span>
              <div className="flex flex-wrap gap-2">
                {CLAIM_OPTIONS.map((opt) => {
                  const checked = selectedClaims.includes(opt.value);
                  return (
                    <button
                      key={opt.value}
                      type="button"
                      onClick={() => toggleClaim(opt.value)}
                      className={`rounded-lg border px-3 py-1.5 text-xs font-medium transition ${
                        checked
                          ? 'border-sky-500 bg-sky-500/15 text-sky-200'
                          : 'border-slate-700 bg-slate-950 text-slate-400 hover:border-slate-600'
                      }`}
                    >
                      {opt.label}
                    </button>
                  );
                })}
              </div>
            </div>

            <div>
              <label
                htmlFor="verifier-purpose"
                className="mb-1 block text-xs font-medium text-slate-300"
              >
                Verification Purpose *
              </label>
              <input
                id="verifier-purpose"
                type="text"
                required
                minLength={3}
                maxLength={300}
                value={purpose}
                onChange={(e) => setPurpose(e.target.value)}
                placeholder="e.g., Employment background check for Software Engineer role"
                className="w-full rounded-lg border border-slate-700 bg-slate-950 px-3.5 py-2 text-sm text-white focus:border-sky-500 focus:outline-none"
              />
            </div>

            <div className="flex justify-end">
              <button
                type="submit"
                disabled={isSubmitting}
                className="inline-flex items-center gap-2 rounded-lg bg-sky-500 px-5 py-2 text-xs font-semibold text-slate-950 transition hover:bg-sky-400 disabled:opacity-60"
              >
                {isSubmitting && <Loader2 className="h-3.5 w-3.5 animate-spin" />}
                Send Disclosure Request
              </button>
            </div>
          </form>
        </section>

        <section className="space-y-4 xl:col-span-7">
          <h2 className="text-base font-semibold text-white">
            Disclosure Requests &amp; Verification History
          </h2>

          {isLoading && !dashboard ? (
            <div className="flex items-center gap-2 text-sm text-slate-300">
              <Loader2 className="h-4 w-4 animate-spin text-sky-400" />
              <span>Loading requests...</span>
            </div>
          ) : !dashboard || dashboard.requests.length === 0 ? (
            <div className="rounded-2xl border border-slate-800 bg-slate-900/60 p-8 text-center text-sm text-slate-400">
              No disclosure requests submitted yet.
            </div>
          ) : (
            <div className="space-y-4">
              {dashboard.requests.map((req) => {
                const verification = verificationById[req.id];
                const disclosedEntries = Object.entries(req.disclosedClaims || {});

                return (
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
                              STATUS_BADGE_STYLES[req.status]
                            }`}
                          >
                            {req.status}
                          </span>
                          <span className="font-mono text-xs text-slate-400">
                            Credential: {req.credentialId}
                          </span>
                        </div>
                        <p className="mt-2 text-xs text-slate-300">{req.purpose}</p>
                        <div className="mt-2 flex flex-wrap gap-1.5">
                          {req.requestedClaims.map((claim) => (
                            <span
                              key={claim}
                              className="rounded bg-slate-800 px-2 py-0.5 text-[11px] text-slate-300"
                            >
                              {CLAIM_LABELS[claim] || claim}
                            </span>
                          ))}
                        </div>
                      </div>

                      <div className="flex flex-col items-end gap-2">
                        <span className="font-mono text-[11px] text-slate-400">
                          Created: {formatTimestamp(req.createdAt)}
                        </span>
                        {req.status === 'APPROVED' && (
                          <button
                            type="button"
                            onClick={() => void handleVerify(req.id)}
                            disabled={verifyingId === req.id}
                            className="inline-flex items-center gap-1.5 rounded-lg bg-emerald-500 px-3.5 py-1.5 text-xs font-semibold text-slate-950 transition hover:bg-emerald-400 disabled:opacity-60"
                          >
                            {verifyingId === req.id ? (
                              <Loader2 className="h-3.5 w-3.5 animate-spin" />
                            ) : (
                              <ShieldCheck className="h-3.5 w-3.5" />
                            )}
                            Verify Signature &amp; Claims
                          </button>
                        )}
                      </div>
                    </div>

                    {req.status === 'APPROVED' && disclosedEntries.length > 0 && (
                      <div className="mt-4 rounded-xl border border-emerald-500/20 bg-slate-950/70 p-4">
                        <h3 className="mb-2 text-xs font-semibold uppercase tracking-wider text-emerald-300">
                          Disclosed Claims (Student-Consented)
                        </h3>
                        <dl className="grid gap-3 sm:grid-cols-3">
                          {disclosedEntries.map(([key, value]) => (
                            <div key={key}>
                              <dt className="text-[11px] text-slate-400">
                                {CLAIM_LABELS[key] || key}
                              </dt>
                              <dd className="text-sm font-medium text-white">{value}</dd>
                            </div>
                          ))}
                        </dl>
                      </div>
                    )}

                    {verification && (
                      <div
                        className={`mt-3 rounded-xl border p-4 text-xs ${
                          verification.cryptographicallyValid
                            ? 'border-emerald-500/30 bg-emerald-950/30 text-emerald-200'
                            : 'border-rose-500/30 bg-rose-950/30 text-rose-200'
                        }`}
                      >
                        <div className="flex flex-wrap items-center justify-between gap-2 font-semibold">
                          <span>
                            {verification.cryptographicallyValid
                              ? 'Cryptographic Verification Passed'
                              : 'Cryptographic Verification Failed'}
                          </span>
                          <span className="font-mono text-[11px]">
                            {verification.algorithm} · Key {verification.signingKeyId}
                          </span>
                        </div>
                        <div className="mt-1.5 text-[11px] opacity-90">
                          Issuer: {verification.issuerName} · Signature:{' '}
                          {verification.signatureValid ? 'Valid' : 'Invalid'} · SHA-256 Digests:{' '}
                          {verification.digestMatchValid ? 'Matched' : 'Mismatch'} · Undisclosed
                          hidden claims: {verification.undisclosedClaimCount}
                        </div>
                        {verification.errorMessage && (
                          <div className="mt-1 text-rose-300">{verification.errorMessage}</div>
                        )}
                      </div>
                    )}
                  </article>
                );
              })}
            </div>
          )}
        </section>
        </div>
      </div>
    </div>
  );
}
