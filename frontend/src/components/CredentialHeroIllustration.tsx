import { Check, Cloud, GraduationCap, Lock, Shield } from 'lucide-react';

const QR_PATTERN = [
  1, 1, 1, 0, 1, 1,
  1, 0, 1, 1, 0, 1,
  1, 1, 1, 0, 1, 0,
  0, 1, 0, 1, 1, 1,
  1, 0, 1, 1, 0, 1,
  1, 1, 0, 1, 1, 1,
];

export function CredentialHeroIllustration() {
  return (
    <div
      aria-hidden="true"
      className="relative mx-auto flex h-[320px] w-full max-w-[520px] items-center justify-center select-none sm:h-[360px]"
    >
      {/* Soft illumination around the floating credential */}
      <div className="pointer-events-none absolute inset-2 rounded-full bg-radial from-emerald-500/22 via-cyan-500/12 to-transparent blur-2xl" />

      {/* Large glowing emerald shield behind the certificate */}
      <div className="pointer-events-none absolute -top-2 flex items-center justify-center">
        <Shield
          className="h-68 w-68 text-emerald-400/35 drop-shadow-[0_0_36px_rgba(16,185,129,0.4)] sm:h-76 sm:w-76"
          strokeWidth={1.2}
          fill="rgba(16, 185, 129, 0.12)"
        />
      </div>

      {/* Subtle neon-green and cyan orbital light ring */}
      <div className="acvs-orbit-ring pointer-events-none absolute h-80 w-80 rounded-full border border-cyan-400/35 shadow-[0_0_28px_rgba(34,211,238,0.25)] sm:h-88 sm:w-88" />

      {/* Circular glowing platform beneath the credential */}
      <div
        className="pointer-events-none absolute bottom-1 h-16 w-80 rounded-full bg-gradient-to-r from-emerald-500/35 via-cyan-400/40 to-emerald-500/35 blur-md"
        style={{ transform: 'rotateX(65deg)' }}
      />
      <div
        className="pointer-events-none absolute bottom-3 h-10 w-68 rounded-full border border-emerald-400/45 bg-slate-900/80 shadow-[0_0_36px_rgba(16,185,129,0.45)]"
        style={{ transform: 'rotateX(72deg)' }}
      />

      {/* Floating cyan cloud with lock symbol */}
      <div className="acvs-float-slow absolute top-1 right-2 z-20 flex items-center justify-center rounded-2xl border border-cyan-400/45 bg-slate-900/85 px-4 py-2.5 shadow-[0_0_28px_rgba(34,211,238,0.35)] backdrop-blur-md sm:right-6">
        <div className="relative flex items-center justify-center">
          <Cloud className="h-9 w-9 text-cyan-300" fill="rgba(34, 211, 238, 0.22)" />
          <Lock className="absolute mt-0.5 h-4 w-4 text-slate-950" strokeWidth={2.5} />
        </div>
      </div>

      {/* Floating 3D dark-blue academic credential card */}
      <div className="acvs-card-3d relative z-10 w-[320px] rounded-2xl bg-gradient-to-br from-emerald-400/60 via-cyan-400/40 to-slate-700/50 p-[1.5px] shadow-[0_26px_55px_-12px_rgba(2,6,23,0.95),0_0_40px_rgba(16,185,129,0.28)] sm:w-[385px]">
        <div className="rounded-2xl bg-gradient-to-br from-[#0b2131]/95 via-[#091928]/95 to-[#06111c]/95 p-6 backdrop-blur-xl">
          {/* Card header */}
          <div className="mb-5 flex items-center gap-3">
            <div className="rounded-xl border border-emerald-400/35 bg-emerald-500/15 p-2.5 text-emerald-300 shadow-[0_0_16px_rgba(16,185,129,0.28)]">
              <GraduationCap className="h-6 w-6" />
            </div>
            <div className="text-base font-semibold tracking-wide text-white">
              Academic Credential
            </div>
          </div>

          {/* Card body: horizontal info lines + QR pattern + green verification seal */}
          <div className="flex items-end justify-between gap-5">
            <div className="flex-1 space-y-3 pb-1">
              <div className="h-3 w-4/5 rounded-full bg-gradient-to-r from-emerald-400/85 to-cyan-400/50 shadow-[0_0_12px_rgba(16,185,129,0.38)]" />
              <div className="h-2.5 w-full rounded-full bg-gradient-to-r from-cyan-400/60 to-slate-600/45" />
              <div className="h-2.5 w-3/4 rounded-full bg-gradient-to-r from-emerald-400/50 to-slate-700/50" />
              <div className="pt-1.5">
                <div className="inline-flex h-9 w-9 items-center justify-center rounded-full border border-emerald-400/60 bg-emerald-500 text-slate-950 shadow-[0_0_20px_rgba(16,185,129,0.7)]">
                  <Check className="h-5 w-5" strokeWidth={3} />
                </div>
              </div>
            </div>

            {/* High-contrast QR-code pattern */}
            <div className="grid grid-cols-6 gap-0.5 rounded-xl border border-cyan-300/45 bg-white p-2 shadow-[0_0_20px_rgba(34,211,238,0.28)]">
              {QR_PATTERN.map((cell, idx) => (
                <span
                  key={idx}
                  className={`h-2.5 w-2.5 rounded-[1px] sm:h-3 sm:w-3 ${
                    cell ? 'bg-slate-950' : 'bg-slate-100'
                  }`}
                />
              ))}
            </div>
          </div>
        </div>
      </div>
    </div>
  );
}
