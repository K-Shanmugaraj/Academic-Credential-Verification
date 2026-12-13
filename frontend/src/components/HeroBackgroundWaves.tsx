export function HeroBackgroundWaves() {
  return (
    <div
      aria-hidden="true"
      className="pointer-events-none absolute inset-0 z-0 overflow-hidden select-none"
    >
      {/* Subtle deep-navy ambient lighting at outer edges */}
      <div className="absolute -top-28 -left-36 h-[380px] w-[380px] rounded-full bg-emerald-500/8 blur-[130px]" />
      <div className="absolute top-16 right-[4%] h-[380px] w-[420px] rounded-full bg-cyan-500/8 blur-[130px]" />

      {/* Fine dotted texture behind the hero illustration */}
      <div
        className="absolute top-6 right-0 h-[420px] w-[50%] opacity-25"
        style={{
          backgroundImage:
            'radial-gradient(rgba(56, 189, 248, 0.25) 1px, transparent 1px)',
          backgroundSize: '20px 20px',
          maskImage: 'radial-gradient(ellipse at 65% 45%, black 15%, transparent 68%)',
          WebkitMaskImage:
            'radial-gradient(ellipse at 65% 45%, black 15%, transparent 68%)',
        }}
      />

      {/* 3 thin, flowing SVG wave curves at 15-22% opacity */}
      <svg
        viewBox="0 0 1440 760"
        preserveAspectRatio="none"
        className="absolute inset-0 h-full w-full"
      >
        <defs>
          <linearGradient id="acvsBalancedWaveLeft" x1="0%" y1="0%" x2="100%" y2="0%">
            <stop offset="0%" stopColor="#10b981" stopOpacity="0.04" />
            <stop offset="40%" stopColor="#10b981" stopOpacity="0.2" />
            <stop offset="80%" stopColor="#22d3ee" stopOpacity="0.18" />
            <stop offset="100%" stopColor="#22d3ee" stopOpacity="0" />
          </linearGradient>

          <linearGradient id="acvsBalancedWaveRight" x1="100%" y1="0%" x2="0%" y2="0%">
            <stop offset="0%" stopColor="#22d3ee" stopOpacity="0.05" />
            <stop offset="40%" stopColor="#2dd4bf" stopOpacity="0.22" />
            <stop offset="80%" stopColor="#10b981" stopOpacity="0.16" />
            <stop offset="100%" stopColor="#10b981" stopOpacity="0" />
          </linearGradient>

          <filter id="acvsBalancedGlow" x="-10%" y="-10%" width="120%" height="120%">
            <feGaussianBlur stdDeviation="2.5" result="blur" />
            <feMerge>
              <feMergeNode in="blur" />
              <feMergeNode in="SourceGraphic" />
            </feMerge>
          </filter>
        </defs>

        {/* Curve 1: Entering from bottom-left and flowing towards the center */}
        <path
          d="M-60,670 C180,610 410,700 740,655"
          fill="none"
          stroke="url(#acvsBalancedWaveLeft)"
          strokeWidth="1.5"
          filter="url(#acvsBalancedGlow)"
        />

        {/* Curve 2: Flowing towards the bottom-right */}
        <path
          d="M700,665 C960,625 1190,545 1480,455"
          fill="none"
          stroke="url(#acvsBalancedWaveRight)"
          strokeWidth="1.6"
          filter="url(#acvsBalancedGlow)"
        />

        {/* Curve 3: Secondary delicate curve along the lower-right edge */}
        <path
          d="M840,715 C1070,680 1270,605 1480,525"
          fill="none"
          stroke="url(#acvsBalancedWaveRight)"
          strokeWidth="1.2"
          opacity="0.85"
        />
      </svg>
    </div>
  );
}
