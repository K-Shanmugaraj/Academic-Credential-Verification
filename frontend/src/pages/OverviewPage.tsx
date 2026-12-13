import {
  CheckCircle2,
  DatabaseZap,
  EyeOff,
  FileSignature,
  KeyRound,
  Landmark,
  Lock,
  ShieldCheck,
  Wallet,
} from 'lucide-react';
import { PublicPageLayout } from '../components/PublicPageLayout';

const WORKFLOW_STEPS = [
  {
    step: '01',
    title: 'Institution Issues Credential',
    description: 'Approved institutions issue digitally signed SD-JWT academic credentials.',
    icon: Landmark,
  },
  {
    step: '02',
    title: 'Student Owns the Credential',
    description: 'Students store credentials in their wallet and generate revocable share links.',
    icon: Wallet,
  },
  {
    step: '03',
    title: 'Student Shares Selectively',
    description: 'Students review requested fields and approve disclosure with consent expiry.',
    icon: EyeOff,
  },
  {
    step: '04',
    title: 'Verifier Validates Credential',
    description: 'Verifiers validate the issuer signature, disclosed claims, and revocation status.',
    icon: CheckCircle2,
  },
];

const SECURITY_CONTROLS = [
  {
    icon: FileSignature,
    title: 'Ed25519',
    description: 'Asymmetric digital signatures for tamper-evident credential authenticity.',
  },
  {
    icon: Lock,
    title: 'AES-256-GCM',
    description: 'Authenticated encryption at rest for institutional private signing keys.',
  },
  {
    icon: DatabaseZap,
    title: 'SHA-256',
    description: 'Salted cryptographic digests protecting individual claim integrity.',
  },
  {
    icon: EyeOff,
    title: 'SD-JWT',
    description: 'Selective disclosure tokens revealing only student-approved claims.',
  },
  {
    icon: KeyRound,
    title: 'JWT',
    description: 'Stateless token authentication enforcing role-based API access.',
  },
  {
    icon: ShieldCheck,
    title: 'BCrypt',
    description: 'Adaptive password hashing before database persistence.',
  },
];

export function OverviewPage() {
  return (
    <PublicPageLayout>
      <div className="space-y-10">
        {/* 1. About ACVS */}
        <section className="max-w-3xl space-y-3">
          <span className="inline-flex items-center gap-2 rounded-full border border-emerald-500/30 bg-emerald-500/10 px-3.5 py-1 text-xs font-medium text-emerald-300">
            <ShieldCheck className="h-3.5 w-3.5" />
            Overview
          </span>
          <h1 className="text-3xl font-bold tracking-tight text-white sm:text-4xl">
            About{' '}
            <span className="bg-gradient-to-r from-emerald-400 to-cyan-400 bg-clip-text text-transparent">
              ACVS
            </span>
          </h1>
          <p className="text-sm leading-relaxed text-slate-300 sm:text-base">
            Traditional academic verification relies on slow manual checks, forgeable documents, and
            full-transcript sharing that overexposes personal data. ACVS enables approved
            institutions to issue tamper-evident digital credentials while giving students explicit
            consent control to share only the specific claims a verifier needs.
          </p>
        </section>

        {/* 2. How It Works */}
        <section className="space-y-4">
          <h2 className="text-xl font-semibold text-white">How It Works</h2>
          <div className="relative">
            <div
              aria-hidden="true"
              className="pointer-events-none absolute left-[12%] right-[12%] top-10 hidden h-px bg-gradient-to-r from-emerald-500/40 via-cyan-400/40 to-emerald-500/40 lg:block"
            />
            <div className="relative grid gap-4 lg:grid-cols-4">
              {WORKFLOW_STEPS.map((item) => {
                const Icon = item.icon;
                return (
                  <div
                    key={item.step}
                    className="flex flex-col rounded-xl border border-slate-800/90 bg-[#081322]/90 p-5 transition hover:border-emerald-500/40"
                  >
                    <div className="flex items-center justify-between">
                      <div className="flex h-10 w-10 items-center justify-center rounded-lg border border-emerald-500/30 bg-emerald-500/10 text-emerald-400">
                        <Icon className="h-5 w-5" />
                      </div>
                      <span className="rounded-md border border-slate-800 bg-slate-900/90 px-2 py-0.5 font-mono text-xs font-semibold text-slate-300">
                        {item.step}
                      </span>
                    </div>
                    <h3 className="mt-4 text-base font-semibold text-white">{item.title}</h3>
                    <p className="mt-1.5 text-sm leading-relaxed text-slate-400">
                      {item.description}
                    </p>
                  </div>
                );
              })}
            </div>
          </div>
        </section>

        {/* 3. Security & Privacy */}
        <section className="space-y-4">
          <h2 className="text-xl font-semibold text-white">Security &amp; Privacy</h2>
          <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
            {SECURITY_CONTROLS.map((item) => {
              const Icon = item.icon;
              return (
                <div
                  key={item.title}
                  className="flex items-start gap-3.5 rounded-xl border border-slate-800/90 bg-[#081322]/90 p-5 transition hover:border-emerald-500/40"
                >
                  <div className="flex h-10 w-10 shrink-0 items-center justify-center rounded-lg border border-emerald-500/25 bg-emerald-500/10 text-emerald-400">
                    <Icon className="h-5 w-5" />
                  </div>
                  <div>
                    <h3 className="text-base font-semibold text-white">{item.title}</h3>
                    <p className="mt-1 text-sm leading-relaxed text-slate-400">
                      {item.description}
                    </p>
                  </div>
                </div>
              );
            })}
          </div>
        </section>
      </div>
    </PublicPageLayout>
  );
}
