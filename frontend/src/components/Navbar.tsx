import { LogOut, ShieldCheck, UserCircle2, UserPlus } from 'lucide-react';
import { Link, NavLink, useNavigate } from 'react-router-dom';
import { getDashboardPathForRole, useAuth } from '../context/AuthContext';

const CENTER_LINKS = [
  { label: 'Home', to: '/' },
  { label: 'Overview', to: '/overview' },
  { label: 'Contact', to: '/contact' },
];

export function Navbar() {
  const { user, isAuthenticated, logout } = useAuth();
  const navigate = useNavigate();

  function handleLogout() {
    logout();
    navigate('/login');
  }

  return (
    <nav className="border-b border-slate-800/80 bg-[#050b14]/95 backdrop-blur">
      <div className="mx-auto flex w-[92%] max-w-[1500px] items-center justify-between py-3">
        <Link
          to="/"
          className="inline-flex items-center gap-2.5 text-base font-bold tracking-tight text-white hover:text-emerald-300"
        >
          <div className="flex h-8 w-8 items-center justify-center rounded-lg border border-emerald-500/40 bg-emerald-500/10 text-emerald-400">
            <ShieldCheck className="h-4.5 w-4.5" />
          </div>
          <span>ACVS</span>
        </Link>

        <div className="hidden items-center gap-1 md:flex">
          {CENTER_LINKS.map((item) => (
            <NavLink
              key={item.label}
              to={item.to}
              end={item.to === '/'}
              className={({ isActive }) =>
                `rounded-lg px-3.5 py-1.5 text-sm font-medium transition ${
                  isActive
                    ? 'border border-emerald-500/30 bg-emerald-500/15 text-emerald-300'
                    : 'text-slate-300 hover:bg-slate-800/60 hover:text-white'
                }`
              }
            >
              {item.label}
            </NavLink>
          ))}
        </div>

        <div className="flex items-center gap-2.5">
          {isAuthenticated && user ? (
            <>
              <Link
                to={getDashboardPathForRole(user.role)}
                className="rounded-lg border border-slate-700 bg-slate-800/80 px-3 py-1.5 text-xs font-medium text-slate-200 transition hover:bg-slate-700"
              >
                Dashboard
              </Link>
              <div className="hidden items-center gap-2 rounded-full border border-slate-800 bg-slate-900 px-3 py-1 text-xs text-slate-300 sm:inline-flex">
                <UserCircle2 className="h-4 w-4 text-emerald-400" />
                <span className="max-w-[140px] truncate">{user.fullName}</span>
                <span className="rounded bg-emerald-500/15 px-1.5 py-0.5 font-mono text-[10px] font-semibold text-emerald-300">
                  {user.role}
                </span>
              </div>
              <button
                type="button"
                onClick={handleLogout}
                className="inline-flex items-center gap-1.5 rounded-lg border border-rose-500/30 bg-rose-500/10 px-3 py-1.5 text-xs font-medium text-rose-200 transition hover:bg-rose-500/20"
              >
                <LogOut className="h-3.5 w-3.5" />
                Sign Out
              </button>
            </>
          ) : (
            <>
              <Link
                to="/login"
                className="rounded-lg border border-slate-700 bg-slate-900/80 px-4 py-1.5 text-xs font-medium text-slate-200 transition hover:border-slate-600 hover:text-white"
              >
                Sign In
              </Link>
              <Link
                to="/register"
                className="inline-flex items-center gap-1.5 rounded-lg bg-emerald-500 px-4 py-1.5 text-xs font-semibold text-slate-950 transition hover:bg-emerald-400"
              >
                <UserPlus className="h-3.5 w-3.5" />
                Create Account
              </Link>
            </>
          )}
        </div>
      </div>
    </nav>
  );
}
