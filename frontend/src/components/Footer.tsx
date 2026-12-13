import { Link } from 'react-router-dom';
import { GraduationCap, Landmark, ShieldCheck, Users } from 'lucide-react';

export function Footer() {
  return (
    <footer
      id="footer"
      className="mt-5 flex flex-wrap items-center justify-between gap-3 border-t border-slate-800/80 pt-3.5 text-xs text-slate-400"
    >
      <div className="inline-flex items-center gap-2 font-medium text-slate-300">
        <ShieldCheck className="h-4 w-4 text-emerald-400" />
        <span>ACVS – Academic Credential Verification System</span>
      </div>

      <div className="flex flex-wrap items-center gap-5">
        <Link to="/login" className="inline-flex items-center gap-1.5 transition hover:text-white">
          <GraduationCap className="h-3.5 w-3.5 text-slate-400" />
          Students
        </Link>
        <Link to="/login" className="inline-flex items-center gap-1.5 transition hover:text-white">
          <Landmark className="h-3.5 w-3.5 text-slate-400" />
          Institutions
        </Link>
        <Link to="/login" className="inline-flex items-center gap-1.5 transition hover:text-white">
          <Users className="h-3.5 w-3.5 text-slate-400" />
          Verifiers
        </Link>
        <Link to="/admin/login" className="inline-flex items-center gap-1.5 transition hover:text-white">
          <ShieldCheck className="h-3.5 w-3.5 text-slate-400" />
          Admin
        </Link>
      </div>
    </footer>
  );
}
