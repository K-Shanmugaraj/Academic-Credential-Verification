import { useCallback, useEffect, useMemo, useState, type FormEvent } from 'react';
import {
  AlertCircle,
  Award,
  Building2,
  CheckCircle2,
  FilePlus2,
  KeyRound,
  Loader2,
  RefreshCw,
  Search,
  ShieldCheck,
  XCircle,
} from 'lucide-react';
import { ConfirmDialog } from '../components/ConfirmDialog';
import { Navbar } from '../components/Navbar';
import {
  extractApiErrorMessage,
  fetchInstitutionDashboard,
  issueAcademicCredential,
  revokeAcademicCredential,
  searchRegisteredStudents,
} from '../services/api';
import type {
  CredentialRecord,
  InstitutionDashboardData,
  RegisteredStudentOption,
} from '../types/credential';
import { formatTimestamp } from '../utils/format';

export function InstitutionDashboardPage() {
  const [dashboard, setDashboard] = useState<InstitutionDashboardData | null>(null);
  const [isLoading, setIsLoading] = useState(true);
  const [errorMessage, setErrorMessage] = useState<string | null>(null);
  const [successMessage, setSuccessMessage] = useState<string | null>(null);

  // Student search & issuance form state
  const [showIssueForm, setShowIssueForm] = useState(false);
  const [studentQuery, setStudentQuery] = useState('');
  const [studentOptions, setStudentOptions] = useState<RegisteredStudentOption[]>([]);
  const [isSearchingStudents, setIsSearchingStudents] = useState(false);

  const [studentEmail, setStudentEmail] = useState('');
  const [studentName, setStudentName] = useState('');
  const [registrationNumber, setRegistrationNumber] = useState('');
  const [degree, setDegree] = useState('');
  const [department, setDepartment] = useState('');
  const [graduationYear, setGraduationYear] = useState(String(new Date().getFullYear()));
  const [cgpa, setCgpa] = useState('');
  const [issueDate, setIssueDate] = useState(new Date().toISOString().slice(0, 10));
  const [isSubmitting, setIsSubmitting] = useState(false);

  // Table search & revocation
  const [credentialSearch, setCredentialSearch] = useState('');
  const [revokeTarget, setRevokeTarget] = useState<CredentialRecord | null>(null);
  const [isRevoking, setIsRevoking] = useState(false);

  const loadDashboard = useCallback(async () => {
    setIsLoading(true);
    setErrorMessage(null);
    try {
      const data = await fetchInstitutionDashboard();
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

  useEffect(() => {
    if (!showIssueForm) {
      return;
    }
    let active = true;
    async function loadStudents() {
      setIsSearchingStudents(true);
      try {
        const list = await searchRegisteredStudents(studentQuery);
        if (active) {
          setStudentOptions(list);
        }
      } catch {
        if (active) {
          setStudentOptions([]);
        }
      } finally {
        if (active) {
          setIsSearchingStudents(false);
        }
      }
    }
    void loadStudents();
    return () => {
      active = false;
    };
  }, [showIssueForm, studentQuery]);

  function handleSelectStudent(option: RegisteredStudentOption) {
    setStudentEmail(option.email);
    setStudentName(option.fullName);
  }

  async function handleConfirmRevoke(reason?: string) {
    if (!revokeTarget) {
      return;
    }
    const trimmed = reason?.trim() ?? '';
    if (trimmed.length < 5) {
      setErrorMessage('Revocation reason must be at least 5 characters.');
      return;
    }

    setIsRevoking(true);
    setErrorMessage(null);
    setSuccessMessage(null);
    try {
      const updated = await revokeAcademicCredential(revokeTarget.credentialId, trimmed);
      setSuccessMessage(`Revoked credential ${updated.credentialId}.`);
      setRevokeTarget(null);
      await loadDashboard();
    } catch (error) {
      setErrorMessage(extractApiErrorMessage(error));
      setRevokeTarget(null);
    } finally {
      setIsRevoking(false);
    }
  }

  async function handleIssueSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setErrorMessage(null);
    setSuccessMessage(null);

    const parsedYear = Number(graduationYear);
    const parsedCgpa = Number(cgpa);
    if (!Number.isInteger(parsedYear) || parsedYear < 1950 || parsedYear > 2100) {
      setErrorMessage('Graduation year must be between 1950 and 2100.');
      return;
    }
    if (Number.isNaN(parsedCgpa) || parsedCgpa < 0 || parsedCgpa > 10) {
      setErrorMessage('CGPA must be between 0.00 and 10.00.');
      return;
    }

    setIsSubmitting(true);
    try {
      const created = await issueAcademicCredential({
        studentEmail: studentEmail.trim(),
        studentName: studentName.trim(),
        registrationNumber: registrationNumber.trim(),
        institutionName: dashboard?.institution.organizationName || undefined,
        degree: degree.trim(),
        department: department.trim(),
        graduationYear: parsedYear,
        cgpa: parsedCgpa,
        issueDate,
      });

      setSuccessMessage(
        `Issued signed SD-JWT credential ${created.credentialId} to ${created.studentEmail}.`
      );
      setStudentEmail('');
      setStudentName('');
      setRegistrationNumber('');
      setDegree('');
      setDepartment('');
      setCgpa('');
      setShowIssueForm(false);
      await loadDashboard();
    } catch (error) {
      setErrorMessage(extractApiErrorMessage(error));
    } finally {
      setIsSubmitting(false);
    }
  }

  const filteredCredentials = useMemo(() => {
    const list: CredentialRecord[] = dashboard?.recentCredentials ?? [];
    const term = credentialSearch.trim().toLowerCase();
    if (!term) {
      return list;
    }
    return list.filter(
      (c) =>
        c.credentialId.toLowerCase().includes(term) ||
        c.studentName.toLowerCase().includes(term) ||
        c.studentEmail.toLowerCase().includes(term) ||
        c.registrationNumber.toLowerCase().includes(term) ||
        c.degree.toLowerCase().includes(term) ||
        c.department.toLowerCase().includes(term)
    );
  }, [dashboard, credentialSearch]);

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
              <Building2 className="h-6 w-6" />
            </div>
            <div>
              <h1 className="text-2xl font-bold tracking-tight text-white sm:text-3xl lg:text-4xl">
                {dashboard?.institution.organizationName || 'Institution Issuer Dashboard'}
              </h1>
              <p className="mt-1.5 text-sm text-slate-300 sm:text-base">
                Issue Ed25519-signed SD-JWT academic credentials and manage your institution&apos;s
                issued records.
              </p>
            </div>
          </div>

          <div className="flex flex-wrap items-center gap-3">
            <button
              type="button"
              onClick={() => setShowIssueForm((prev) => !prev)}
              className="inline-flex items-center gap-2 rounded-xl bg-emerald-500 px-4 py-2.5 text-sm font-semibold text-slate-950 transition hover:bg-emerald-400"
            >
              <FilePlus2 className="h-4 w-4" />
              {showIssueForm ? 'Close Issuance Form' : 'Issue New Credential'}
            </button>

            <button
              type="button"
              onClick={() => void loadDashboard()}
              disabled={isLoading}
              className="inline-flex items-center gap-2 rounded-xl border border-slate-700 bg-slate-900/90 px-4 py-2.5 text-sm font-medium text-slate-200 transition hover:border-emerald-500/40 hover:bg-slate-800 hover:text-white disabled:opacity-60"
            >
              <RefreshCw className={`h-4 w-4 ${isLoading ? 'animate-spin' : ''}`} />
              Refresh
            </button>
          </div>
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
          <div className="flex items-center gap-2.5 py-12 text-sm text-slate-300">
            <Loader2 className="h-5 w-5 animate-spin text-emerald-400" />
            <span>Loading institution dashboard...</span>
          </div>
        ) : (
          dashboard && (
            <>
              <section className="mb-10 grid gap-5 sm:grid-cols-2 lg:grid-cols-4">
                <article className="rounded-2xl border border-slate-800/90 bg-[#081322]/90 p-6 transition hover:border-slate-700">
                  <span className="text-xs font-semibold uppercase tracking-wider text-slate-400">
                    Total Issued
                  </span>
                  <div className="mt-2.5 text-4xl font-bold tracking-tight text-white">
                    {dashboard.totalIssuedCredentials}
                  </div>
                </article>

                <article className="rounded-2xl border border-slate-800/90 bg-[#081322]/90 p-6 transition hover:border-emerald-500/30">
                  <span className="text-xs font-semibold uppercase tracking-wider text-slate-400">
                    Active Credentials
                  </span>
                  <div className="mt-2.5 text-4xl font-bold tracking-tight text-emerald-400">
                    {dashboard.activeCredentials}
                  </div>
                </article>

                <article className="rounded-2xl border border-slate-800/90 bg-[#081322]/90 p-6 transition hover:border-rose-500/30">
                  <span className="text-xs font-semibold uppercase tracking-wider text-slate-400">
                    Revoked
                  </span>
                  <div className="mt-2.5 text-4xl font-bold tracking-tight text-rose-400">
                    {dashboard.revokedCredentials}
                  </div>
                </article>

                <article className="rounded-2xl border border-slate-800 bg-slate-900/75 p-5">
                  <div className="flex items-center justify-between">
                    <span className="text-xs font-medium uppercase tracking-wider text-slate-400">
                      Signing Key
                    </span>
                    <KeyRound className="h-4 w-4 text-amber-300" />
                  </div>
                  <div className="mt-2 font-mono text-sm font-semibold text-white">
                    {dashboard.signingKey.algorithm}
                  </div>
                  <div className="mt-1 truncate font-mono text-[11px] text-slate-400">
                    {dashboard.signingKey.keyId}
                  </div>
                </article>
              </section>

              {showIssueForm && (
                <section className="mb-8 rounded-2xl border border-emerald-500/30 bg-slate-900/85 p-6 shadow-xl">
                  <h2 className="mb-1 text-lg font-semibold text-white">
                    Issue New Academic Credential
                  </h2>
                  <p className="mb-5 text-xs text-slate-400">
                    Signed with Ed25519 (SD-JWT) and salted SHA-256 claim digests. Private
                    keys remain encrypted outside MySQL.
                  </p>

                  <div className="mb-5 rounded-xl border border-slate-800 bg-slate-950/70 p-4">
                    <label
                      htmlFor="student-lookup"
                      className="mb-2 block text-xs font-medium text-slate-300"
                    >
                      Search Registered Active Students
                    </label>
                    <div className="relative mb-3">
                      <Search className="pointer-events-none absolute top-1/2 left-3 h-4 w-4 -translate-y-1/2 text-slate-500" />
                      <input
                        id="student-lookup"
                        type="search"
                        value={studentQuery}
                        onChange={(e) => setStudentQuery(e.target.value)}
                        placeholder="Filter students by name or email..."
                        className="w-full rounded-lg border border-slate-700 bg-slate-900 py-2 pr-3 pl-9 text-xs text-white placeholder-slate-500 focus:border-emerald-500 focus:outline-none"
                      />
                    </div>
                    {isSearchingStudents ? (
                      <div className="text-xs text-slate-400">Searching students...</div>
                    ) : studentOptions.length === 0 ? (
                      <div className="text-xs text-slate-500">
                        No active student accounts match your filter.
                      </div>
                    ) : (
                      <div className="flex max-h-28 flex-wrap gap-2 overflow-y-auto">
                        {studentOptions.map((opt) => (
                          <button
                            key={opt.id}
                            type="button"
                            onClick={() => handleSelectStudent(opt)}
                            className={`rounded-lg border px-2.5 py-1.5 text-left text-xs transition ${
                              studentEmail === opt.email
                                ? 'border-emerald-500 bg-emerald-500/15 text-emerald-200'
                                : 'border-slate-700 bg-slate-900 text-slate-300 hover:border-slate-600'
                            }`}
                          >
                            <span className="font-medium">{opt.fullName}</span>{' '}
                            <span className="font-mono text-[11px] text-slate-400">
                              ({opt.email})
                            </span>
                          </button>
                        ))}
                      </div>
                    )}
                  </div>

                  <form onSubmit={handleIssueSubmit} className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
                    <div>
                      <label htmlFor="issue-email" className="mb-1 block text-xs font-medium text-slate-300">
                        Student Email *
                      </label>
                      <input
                        id="issue-email"
                        type="email"
                        required
                        value={studentEmail}
                        onChange={(e) => setStudentEmail(e.target.value)}
                        placeholder="student@university.edu"
                        className="w-full rounded-lg border border-slate-700 bg-slate-950 px-3 py-2 text-sm text-white focus:border-emerald-500 focus:outline-none"
                      />
                    </div>

                    <div>
                      <label htmlFor="issue-name" className="mb-1 block text-xs font-medium text-slate-300">
                        Student Full Name *
                      </label>
                      <input
                        id="issue-name"
                        type="text"
                        required
                        value={studentName}
                        onChange={(e) => setStudentName(e.target.value)}
                        placeholder="Ananya Rao"
                        className="w-full rounded-lg border border-slate-700 bg-slate-950 px-3 py-2 text-sm text-white focus:border-emerald-500 focus:outline-none"
                      />
                    </div>

                    <div>
                      <label htmlFor="issue-reg" className="mb-1 block text-xs font-medium text-slate-300">
                        Registration Number *
                      </label>
                      <input
                        id="issue-reg"
                        type="text"
                        required
                        value={registrationNumber}
                        onChange={(e) => setRegistrationNumber(e.target.value)}
                        placeholder="21CS1042"
                        className="w-full rounded-lg border border-slate-700 bg-slate-950 px-3 py-2 text-sm text-white focus:border-emerald-500 focus:outline-none"
                      />
                    </div>

                    <div>
                      <label htmlFor="issue-degree" className="mb-1 block text-xs font-medium text-slate-300">
                        Degree *
                      </label>
                      <input
                        id="issue-degree"
                        type="text"
                        required
                        value={degree}
                        onChange={(e) => setDegree(e.target.value)}
                        placeholder="B.Tech in Computer Science"
                        className="w-full rounded-lg border border-slate-700 bg-slate-950 px-3 py-2 text-sm text-white focus:border-emerald-500 focus:outline-none"
                      />
                    </div>

                    <div>
                      <label htmlFor="issue-dept" className="mb-1 block text-xs font-medium text-slate-300">
                        Department *
                      </label>
                      <input
                        id="issue-dept"
                        type="text"
                        required
                        value={department}
                        onChange={(e) => setDepartment(e.target.value)}
                        placeholder="Computer Science & Engineering"
                        className="w-full rounded-lg border border-slate-700 bg-slate-950 px-3 py-2 text-sm text-white focus:border-emerald-500 focus:outline-none"
                      />
                    </div>

                    <div className="grid grid-cols-3 gap-3">
                      <div>
                        <label htmlFor="issue-year" className="mb-1 block text-xs font-medium text-slate-300">
                          Grad Year *
                        </label>
                        <input
                          id="issue-year"
                          type="number"
                          required
                          min={1950}
                          max={2100}
                          value={graduationYear}
                          onChange={(e) => setGraduationYear(e.target.value)}
                          className="w-full rounded-lg border border-slate-700 bg-slate-950 px-3 py-2 text-sm text-white focus:border-emerald-500 focus:outline-none"
                        />
                      </div>

                      <div>
                        <label htmlFor="issue-cgpa" className="mb-1 block text-xs font-medium text-slate-300">
                          CGPA *
                        </label>
                        <input
                          id="issue-cgpa"
                          type="number"
                          step="0.01"
                          min={0}
                          max={10}
                          required
                          value={cgpa}
                          onChange={(e) => setCgpa(e.target.value)}
                          placeholder="9.25"
                          className="w-full rounded-lg border border-slate-700 bg-slate-950 px-3 py-2 text-sm text-white focus:border-emerald-500 focus:outline-none"
                        />
                      </div>

                      <div>
                        <label htmlFor="issue-date" className="mb-1 block text-xs font-medium text-slate-300">
                          Issue Date *
                        </label>
                        <input
                          id="issue-date"
                          type="date"
                          required
                          value={issueDate}
                          onChange={(e) => setIssueDate(e.target.value)}
                          className="w-full rounded-lg border border-slate-700 bg-slate-950 px-3 py-2 text-sm text-white focus:border-emerald-500 focus:outline-none"
                        />
                      </div>
                    </div>

                    <div className="flex justify-end gap-3 sm:col-span-2 lg:col-span-3">
                      <button
                        type="button"
                        onClick={() => setShowIssueForm(false)}
                        className="rounded-lg border border-slate-700 bg-slate-800 px-4 py-2 text-xs font-medium text-slate-200 hover:bg-slate-700"
                      >
                        Cancel
                      </button>
                      <button
                        type="submit"
                        disabled={isSubmitting}
                        className="inline-flex items-center gap-2 rounded-lg bg-emerald-500 px-5 py-2 text-xs font-semibold text-slate-950 hover:bg-emerald-400 disabled:opacity-60"
                      >
                        {isSubmitting && <Loader2 className="h-3.5 w-3.5 animate-spin" />}
                        Sign &amp; Issue Credential
                      </button>
                    </div>
                  </form>
                </section>
              )}

              <section className="rounded-2xl border border-slate-800 bg-slate-900/75 shadow-lg">
                <div className="flex flex-col gap-3 border-b border-slate-800 p-5 sm:flex-row sm:items-center sm:justify-between">
                  <div className="flex items-center gap-2">
                    <Award className="h-5 w-5 text-emerald-400" />
                    <h2 className="text-base font-semibold text-white">Issued Credentials</h2>
                  </div>

                  <div className="relative w-full sm:w-72">
                    <Search className="pointer-events-none absolute top-1/2 left-3 h-4 w-4 -translate-y-1/2 text-slate-500" />
                    <input
                      type="search"
                      value={credentialSearch}
                      onChange={(e) => setCredentialSearch(e.target.value)}
                      placeholder="Search ID, student, degree..."
                      className="w-full rounded-xl border border-slate-800 bg-slate-950 py-2 pr-3 pl-9 text-xs text-white placeholder-slate-500 focus:border-emerald-500 focus:outline-none"
                    />
                  </div>
                </div>

                {filteredCredentials.length === 0 ? (
                  <div className="p-8 text-center text-sm text-slate-400">
                    No issued credentials found.
                  </div>
                ) : (
                  <div className="overflow-x-auto">
                    <table className="w-full text-left text-sm">
                      <thead className="border-b border-slate-800 bg-slate-950/60 text-xs uppercase tracking-wider text-slate-400">
                        <tr>
                          <th className="px-5 py-3.5">Credential ID</th>
                          <th className="px-5 py-3.5">Student</th>
                          <th className="px-5 py-3.5">Academic Details</th>
                          <th className="px-5 py-3.5">Cryptographic Proof</th>
                          <th className="px-5 py-3.5">Issued At</th>
                          <th className="px-5 py-3.5 text-right">Lifecycle</th>
                        </tr>
                      </thead>
                      <tbody className="divide-y divide-slate-800">
                        {filteredCredentials.map((cred) => (
                          <tr key={cred.credentialId} className="hover:bg-slate-800/30">
                            <td className="px-5 py-4 font-mono text-xs font-semibold text-emerald-300">
                              <div>{cred.credentialId}</div>
                              <span
                                className={`mt-1 inline-block rounded px-1.5 py-0.5 text-[10px] ${
                                  cred.status === 'ISSUED'
                                    ? 'bg-emerald-500/15 text-emerald-300'
                                    : 'bg-rose-500/15 text-rose-300'
                                }`}
                              >
                                {cred.status === 'ISSUED' ? 'ACTIVE' : 'REVOKED'}
                              </span>
                            </td>
                            <td className="px-5 py-4">
                              <div className="font-medium text-white">{cred.studentName}</div>
                              <div className="font-mono text-xs text-slate-400">
                                {cred.studentEmail}
                              </div>
                              <div className="text-xs text-slate-400">
                                Reg: {cred.registrationNumber}
                              </div>
                            </td>
                            <td className="px-5 py-4 text-xs">
                              <div className="font-medium text-slate-200">{cred.degree}</div>
                              <div className="text-slate-400">
                                {cred.department} · Class of {cred.graduationYear}
                              </div>
                              <div className="text-slate-300">CGPA: {cred.cgpa}</div>
                            </td>
                            <td className="px-5 py-4 text-xs">
                              <span
                                className={`inline-flex items-center gap-1 rounded-full border px-2.5 py-0.5 font-mono text-[11px] ${
                                  cred.cryptographicallyVerified
                                    ? 'border-emerald-500/30 bg-emerald-500/10 text-emerald-300'
                                    : 'border-rose-500/30 bg-rose-500/10 text-rose-300'
                                }`}
                              >
                                <ShieldCheck className="h-3 w-3" />
                                {cred.cryptographicallyVerified ? 'Ed25519 Verified' : 'Invalid'}
                              </span>
                              <div className="mt-1 font-mono text-[10px] text-slate-500">
                                SHA-256: {cred.payloadHash.slice(0, 16)}...
                              </div>
                            </td>
                            <td className="px-5 py-4 font-mono text-xs text-slate-300">
                              {formatTimestamp(cred.createdAt)}
                            </td>
                            <td className="px-5 py-4 text-right text-xs">
                              {cred.status === 'ISSUED' ? (
                                <button
                                  type="button"
                                  onClick={() => setRevokeTarget(cred)}
                                  className="inline-flex items-center gap-1 rounded-lg border border-rose-500/40 bg-rose-500/10 px-2.5 py-1 text-xs font-semibold text-rose-200 transition hover:bg-rose-500/20"
                                >
                                  <XCircle className="h-3.5 w-3.5" />
                                  Revoke
                                </button>
                              ) : (
                                <div className="text-right text-[11px] text-rose-300">
                                  <div>Revoked</div>
                                  {cred.revocationReason && (
                                    <div className="max-w-[160px] truncate text-slate-400">
                                      {cred.revocationReason}
                                    </div>
                                  )}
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

      <ConfirmDialog
        open={revokeTarget !== null}
        title="Revoke Academic Credential"
        description={`Revoke credential ${revokeTarget?.credentialId} for ${revokeTarget?.studentName}? This action is permanent and will invalidate all future and existing verifications.`}
        confirmLabel="Confirm Revocation"
        variant="danger"
        showReasonInput
        reasonLabel="Mandatory Revocation Reason (min 5 chars)"
        reasonPlaceholder="e.g., Issued with incorrect degree details or academic misconduct."
        isSubmitting={isRevoking}
        onCancel={() => setRevokeTarget(null)}
        onConfirm={handleConfirmRevoke}
      />
    </div>
  );
}
