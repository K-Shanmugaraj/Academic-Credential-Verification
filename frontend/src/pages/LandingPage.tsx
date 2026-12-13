import {
  ArrowRight,
  Landmark,
  Layers,
  Lock,
  ShieldCheck,
  UserPlus,
} from 'lucide-react';
import { Link } from 'react-router-dom';
import { CredentialHeroIllustration } from '../components/CredentialHeroIllustration';
import { Footer } from '../components/Footer';
import { HeroBackgroundWaves } from '../components/HeroBackgroundWaves';
import { Navbar } from '../components/Navbar';
import { getDashboardPathForRole, useAuth } from '../context/AuthContext';

export function LandingPage() {
  const { user, isAuthenticated } = useAuth();

  return (
    <div className="relative flex min-h-screen flex-col overflow-x-hidden bg-[#040a12] text-slate-100">
      <HeroBackgroundWaves />
      <div className="relative z-10 flex flex-1 flex-col">
        <Navbar />

        <main className="mx-auto flex w-[92%] max-w-[1500px] flex-1 flex-col justify-between py-6 lg:py-8">
          <section className="grid gap-6 lg:grid-cols-[52fr_48fr] lg:items-center">
            <div>
            <div className="mb-4 flex flex-wrap items-center gap-2">
              <span className="inline-flex items-center gap-1.5 rounded-full border border-emerald-500/30 bg-emerald-500/10 px-3 py-1 text-[11px] font-medium text-emerald-300">
                <ShieldCheck className="h-3.5 w-3.5" />
                Privacy-First
              </span>
              <span className="inline-flex items-center gap-1.5 rounded-full border border-sky-500/30 bg-sky-500/10 px-3 py-1 text-[11px] font-medium text-sky-300">
                <Lock className="h-3.5 w-3.5" />
                Secure Verification
              </span>
              <span className="inline-flex items-center gap-1.5 rounded-full border border-cyan-500/30 bg-cyan-500/10 px-3 py-1 text-[11px] font-medium text-cyan-300">
                <Layers className="h-3.5 w-3.5" />
                Selective Disclosure
              </span>
            </div>

            <h1 className="text-3xl font-bold tracking-tight text-white sm:text-4xl lg:text-[3.125rem] lg:leading-[1.1]">
              Verify Academic Credentials.
              <span className="mt-1.5 block bg-gradient-to-r from-emerald-400 to-cyan-300 bg-clip-text text-transparent">
                Share Only What Matters.
              </span>
            </h1>

            <p className="mt-4 max-w-xl text-[18px] leading-[1.6] text-slate-300 sm:text-[19px]">
              A privacy-preserving, secure cloud-based platform to issue, manage, and verify
              tamper-evident academic credentials with selective disclosure.
            </p>

            <div className="mt-6 flex flex-wrap items-center gap-3">
              {isAuthenticated && user ? (
                <Link
                  to={getDashboardPathForRole(user.role)}
                  className="inline-flex items-center gap-2 rounded-xl bg-emerald-500 px-5 py-2.5 text-sm font-semibold text-slate-950 transition duration-200 hover:bg-emerald-400 hover:shadow-[0_0_20px_rgba(16,185,129,0.28)]"
                >
                  Open {user.role.toLowerCase()} dashboard
                  <ArrowRight className="h-4 w-4" />
                </Link>
              ) : (
                <>
                  <Link
                    to="/login"
                    className="inline-flex items-center gap-2 rounded-xl bg-emerald-500 px-5 py-2.5 text-sm font-semibold text-slate-950 transition duration-200 hover:bg-emerald-400 hover:shadow-[0_0_20px_rgba(16,185,129,0.28)]"
                  >
                    Sign In
                    <ArrowRight className="h-4 w-4" />
                  </Link>
                  <Link
                    to="/register"
                    className="inline-flex items-center gap-2 rounded-xl border border-slate-700 bg-slate-900/80 px-5 py-2.5 text-sm font-medium text-slate-200 transition duration-200 hover:border-slate-500 hover:bg-slate-800/80 hover:text-white"
                  >
                    <UserPlus className="h-4 w-4" />
                    Create Account
                  </Link>
                </>
              )}
            </div>
          </div>

          <div>
            <CredentialHeroIllustration />
          </div>
        </section>

        <section id="features" className="mt-6 grid gap-4 md:grid-cols-3">
          <article className="flex h-full items-start gap-3.5 rounded-2xl border border-slate-800/90 bg-gradient-to-br from-slate-900/80 to-slate-900/40 p-5 backdrop-blur transition duration-200 hover:border-slate-700 hover:bg-slate-900/90">
            <div className="mt-0.5 shrink-0 rounded-xl border border-emerald-500/25 bg-emerald-500/10 p-2.5 text-emerald-400">
              <ShieldCheck className="h-5 w-5" />
            </div>
            <div>
              <h2 className="text-lg font-semibold text-white">Tamper-Evident Credentials</h2>
              <p className="mt-1.5 text-[15.5px] leading-relaxed text-slate-400">
                Digitally signed credentials with cryptographic protection.
              </p>
            </div>
          </article>

          <article className="flex h-full items-start gap-3.5 rounded-2xl border border-slate-800/90 bg-gradient-to-br from-slate-900/80 to-slate-900/40 p-5 backdrop-blur transition duration-200 hover:border-slate-700 hover:bg-slate-900/90">
            <div className="mt-0.5 shrink-0 rounded-xl border border-sky-500/25 bg-sky-500/10 p-2.5 text-sky-400">
              <Layers className="h-5 w-5" />
            </div>
            <div>
              <h2 className="text-lg font-semibold text-white">Selective Disclosure &amp; Consent</h2>
              <p className="mt-1.5 text-[15.5px] leading-relaxed text-slate-400">
                Share only the required academic claims with your consent.
              </p>
            </div>
          </article>

          <article className="flex h-full items-start gap-3.5 rounded-2xl border border-slate-800/90 bg-gradient-to-br from-slate-900/80 to-slate-900/40 p-5 backdrop-blur transition duration-200 hover:border-slate-700 hover:bg-slate-900/90">
            <div className="mt-0.5 shrink-0 rounded-xl border border-amber-500/25 bg-amber-500/10 p-2.5 text-amber-400">
              <Landmark className="h-5 w-5" />
            </div>
            <div>
              <h2 className="text-lg font-semibold text-white">Trusted Issuer Governance</h2>
              <p className="mt-1.5 text-[15.5px] leading-relaxed text-slate-400">
                Verified institutions with traceable and auditable records.
              </p>
            </div>
          </article>
        </section>

        <Footer />
      </main>
      </div>
    </div>
  );
}
