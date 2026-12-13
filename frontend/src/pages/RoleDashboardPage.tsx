import { useEffect, useState } from 'react';
import {
  AlertCircle,
  Building2,
  CheckCircle2,
  GraduationCap,
  Loader2,
  ShieldCheck,
} from 'lucide-react';
import { Navbar } from '../components/Navbar';
import { useAuth } from '../context/AuthContext';
import { extractApiErrorMessage, fetchRoleDashboard } from '../services/api';
import type { DashboardSummary, Role } from '../types/auth';

const ROLE_METADATA: Record<
  Exclude<Role, 'ADMIN'>,
  {
    title: string;
    subtitle: string;
    placeholders: { title: string; description: string }[];
  }
> = {
  INSTITUTION: {
    title: 'Institution Issuer Dashboard',
    subtitle: 'Verified academic institution control center (Phase 2 placeholder).',
    placeholders: [
      {
        title: 'Ed25519 Signing Key Custody',
        description: 'Key generation and institution public key registry planned for Phase 3.',
      },
      {
        title: 'Credential Issuance Pipeline',
        description: 'Signed and encrypted academic credential issuance planned for Phase 3.',
      },
      {
        title: 'Revocation & Audit Registry',
        description: 'Credential status tracking and audit logs planned for Phase 4.',
      },
    ],
  },
  STUDENT: {
    title: 'Student Credential Wallet',
    subtitle: 'Personal academic credential workspace (Phase 2 placeholder).',
    placeholders: [
      {
        title: 'Issued Academic Credentials',
        description: 'Encrypted credential records issued by verified institutions arrive in Phase 3.',
      },
      {
        title: 'Privacy-Preserving Disclosure',
        description: 'Selective claim sharing and verification tokens arrive in Phase 4.',
      },
      {
        title: 'Verification Access History',
        description: 'Audit trail of verifier checks will appear here in Phase 4.',
      },
    ],
  },
  VERIFIER: {
    title: 'Verifier Portal Dashboard',
    subtitle: 'Employer and third-party credential verification workspace (Phase 2 placeholder).',
    placeholders: [
      {
        title: 'Signature & Hash Verification',
        description: 'Ed25519 signature and SHA-256 integrity verification planned for Phase 3.',
      },
      {
        title: 'Selective Claim Inspection',
        description: 'Privacy-preserving claim validation without over-sharing arrives in Phase 4.',
      },
      {
        title: 'Verification Reports',
        description: 'Timestamped verification audit summaries planned for Phase 4.',
      },
    ],
  },
};

function RoleIcon({ role }: { role: Exclude<Role, 'ADMIN'> }) {
  switch (role) {
    case 'INSTITUTION':
      return <Building2 className="h-5 w-5 text-amber-300" />;
    case 'STUDENT':
      return <GraduationCap className="h-5 w-5 text-emerald-300" />;
    case 'VERIFIER':
      return <ShieldCheck className="h-5 w-5 text-sky-300" />;
  }
}

export function RoleDashboardPage({ expectedRole }: { expectedRole: Exclude<Role, 'ADMIN'> }) {
  const { user } = useAuth();
  const [summary, setSummary] = useState<DashboardSummary | null>(null);
  const [isLoading, setIsLoading] = useState(true);
  const [errorMessage, setErrorMessage] = useState<string | null>(null);

  useEffect(() => {
    let active = true;

    async function loadDashboard() {
      setIsLoading(true);
      setErrorMessage(null);
      try {
        const data = await fetchRoleDashboard(expectedRole);
        if (active) {
          setSummary(data);
        }
      } catch (error) {
        if (active) {
          setErrorMessage(extractApiErrorMessage(error));
        }
      } finally {
        if (active) {
          setIsLoading(false);
        }
      }
    }

    void loadDashboard();
    return () => {
      active = false;
    };
  }, [expectedRole]);

  const meta = ROLE_METADATA[expectedRole];

  return (
    <div className="min-h-screen bg-gradient-to-b from-slate-950 via-slate-900 to-slate-950 text-slate-100">
      <Navbar />

      <div className="mx-auto max-w-5xl px-6 py-12">
        <header className="mb-8 flex flex-col gap-4 rounded-2xl border border-slate-800 bg-slate-900/80 p-6 sm:flex-row sm:items-center sm:justify-between">
          <div className="flex items-start gap-3">
            <div className="rounded-xl bg-slate-800 p-2.5">
              <RoleIcon role={expectedRole} />
            </div>
            <div>
              <h1 className="text-2xl font-bold text-white">{meta.title}</h1>
              <p className="mt-1 text-sm text-slate-400">{meta.subtitle}</p>
            </div>
          </div>

          {user && (
            <div className="rounded-xl border border-slate-800 bg-slate-950 px-4 py-2.5 text-xs">
              <div className="font-semibold text-white">{user.fullName}</div>
              <div className="text-slate-400">{user.email}</div>
              {user.organizationName && (
                <div className="mt-0.5 text-slate-300">{user.organizationName}</div>
              )}
            </div>
          )}
        </header>

        <section className="mb-8 rounded-2xl border border-slate-800 bg-slate-900/70 p-6">
          <h2 className="mb-3 text-sm font-semibold uppercase tracking-wider text-slate-400">
            Backend Role Authorization Check
          </h2>

          {isLoading && (
            <div className="inline-flex items-center gap-2 text-sm text-sky-300">
              <Loader2 className="h-4 w-4 animate-spin" />
              Verifying role authorization with backend...
            </div>
          )}

          {!isLoading && errorMessage && (
            <div className="flex items-start gap-2.5 rounded-xl border border-rose-500/30 bg-rose-950/40 p-4 text-sm text-rose-200">
              <AlertCircle className="mt-0.5 h-4 w-4 shrink-0 text-rose-400" />
              <span>{errorMessage}</span>
            </div>
          )}

          {!isLoading && summary && (
            <div className="flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between">
              <div className="flex items-center gap-2.5 text-sm text-emerald-300">
                <CheckCircle2 className="h-5 w-5 shrink-0" />
                <span>{summary.message}</span>
              </div>
              <div className="flex items-center gap-2 text-xs font-mono">
                <span className="rounded bg-slate-800 px-2.5 py-1 text-slate-200">
                  ROLE_{summary.role}
                </span>
                <span className="rounded bg-emerald-500/15 px-2.5 py-1 text-emerald-300">
                  {summary.status}
                </span>
                {summary.role === 'INSTITUTION' && (
                  <span className="rounded bg-amber-500/15 px-2.5 py-1 text-amber-300">
                    {summary.trustedIssuer ? 'TRUSTED_ISSUER' : 'UNVERIFIED'}
                  </span>
                )}
              </div>
            </div>
          )}
        </section>

        <section className="grid gap-5 md:grid-cols-3">
          {meta.placeholders.map((item) => (
            <article
              key={item.title}
              className="rounded-2xl border border-dashed border-slate-700 bg-slate-900/40 p-5"
            >
              <span className="mb-2 inline-block rounded bg-slate-800 px-2 py-0.5 text-[10px] font-semibold uppercase tracking-wider text-slate-400">
                Upcoming Phase
              </span>
              <h3 className="text-base font-semibold text-white">{item.title}</h3>
              <p className="mt-2 text-sm leading-relaxed text-slate-400">
                {item.description}
              </p>
            </article>
          ))}
        </section>
      </div>
    </div>
  );
}
