import { useState, type ReactNode } from 'react';
import {
  Building2,
  ClipboardList,
  Home,
  LayoutDashboard,
  LogOut,
  Menu,
  ShieldCheck,
  Users,
  X,
} from 'lucide-react';
import { Link, NavLink, useNavigate } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';

const NAV_ITEMS = [
  { to: '/admin/dashboard', label: 'Overview', icon: LayoutDashboard },
  { to: '/admin/institutions', label: 'Institutions', icon: Building2 },
  { to: '/admin/users', label: 'Users', icon: Users },
  { to: '/admin/audit-logs', label: 'Audit Logs', icon: ClipboardList },
];

export function AdminLayout({
  title,
  subtitle,
  children,
}: {
  title: string;
  subtitle: string;
  children: ReactNode;
}) {
  const { user, logout } = useAuth();
  const navigate = useNavigate();
  const [mobileMenuOpen, setMobileMenuOpen] = useState(false);

  function handleLogout() {
    logout();
    navigate('/admin/login');
  }

  return (
    <div className="min-h-screen bg-slate-950 text-slate-100 lg:flex">
      {/* Mobile top bar */}
      <div className="flex items-center justify-between border-b border-slate-800 bg-slate-950 px-4 py-3 lg:hidden">
        <Link to="/admin/dashboard" className="inline-flex items-center gap-2 text-sm font-semibold text-white">
          <ShieldCheck className="h-5 w-5 text-purple-400" />
          <span>ACVS Admin</span>
        </Link>
        <button
          type="button"
          onClick={() => setMobileMenuOpen((prev) => !prev)}
          aria-label="Toggle admin navigation"
          className="rounded-lg border border-slate-800 bg-slate-900 p-2 text-slate-300"
        >
          {mobileMenuOpen ? <X className="h-5 w-5" /> : <Menu className="h-5 w-5" />}
        </button>
      </div>

      {/* Sidebar */}
      <aside
        className={`${
          mobileMenuOpen ? 'block' : 'hidden'
        } w-full shrink-0 border-b border-slate-800 bg-slate-900/70 lg:flex lg:w-64 lg:flex-col lg:justify-between lg:border-b-0 lg:border-r`}
      >
        <div className="p-5">
          <Link
            to="/admin/dashboard"
            className="mb-8 hidden items-center gap-2.5 text-base font-bold tracking-tight text-white lg:inline-flex"
          >
            <div className="rounded-lg bg-purple-500/15 p-1.5 text-purple-400">
              <ShieldCheck className="h-5 w-5" />
            </div>
            <span>ACVS Admin</span>
          </Link>

          <nav className="space-y-1.5" aria-label="Admin sidebar">
            {NAV_ITEMS.map(({ to, label, icon: Icon }) => (
              <NavLink
                key={to}
                to={to}
                onClick={() => setMobileMenuOpen(false)}
                className={({ isActive }) =>
                  `flex items-center gap-3 rounded-xl px-3.5 py-2.5 text-sm font-medium transition ${
                    isActive
                      ? 'border border-purple-500/30 bg-purple-500/15 text-purple-200'
                      : 'text-slate-300 hover:bg-slate-800/80 hover:text-white'
                  }`
                }
              >
                <Icon className="h-4 w-4 shrink-0" />
                <span>{label}</span>
              </NavLink>
            ))}
          </nav>

          <div className="mt-6 border-t border-slate-800 pt-4">
            <Link
              to="/"
              className="flex items-center gap-3 rounded-xl px-3.5 py-2 text-xs font-medium text-slate-400 transition hover:bg-slate-800/60 hover:text-slate-200"
            >
              <Home className="h-4 w-4" />
              <span>Public Landing Page</span>
            </Link>
          </div>
        </div>

        <div className="border-t border-slate-800 p-5">
          {user && (
            <div className="mb-3 rounded-xl border border-slate-800 bg-slate-950/80 p-3">
              <div className="truncate text-xs font-semibold text-white">{user.fullName}</div>
              <div className="truncate text-[11px] text-slate-400">{user.email}</div>
              <span className="mt-1.5 inline-block rounded bg-purple-500/15 px-1.5 py-0.5 font-mono text-[10px] font-semibold text-purple-300">
                ROLE_ADMIN
              </span>
            </div>
          )}
          <button
            type="button"
            onClick={handleLogout}
            className="flex w-full items-center justify-center gap-2 rounded-xl border border-rose-500/30 bg-rose-500/10 px-3.5 py-2 text-xs font-medium text-rose-200 transition hover:bg-rose-500/20"
          >
            <LogOut className="h-3.5 w-3.5" />
            Sign Out
          </button>
        </div>
      </aside>

      {/* Main content */}
      <main className="flex-1 bg-gradient-to-b from-slate-950 via-slate-900/40 to-slate-950">
        <div className="mx-auto w-[94%] max-w-[1500px] py-8">
          <header className="mb-8">
            <h1 className="text-2xl font-bold tracking-tight text-white">{title}</h1>
            <p className="mt-1 text-sm text-slate-400">{subtitle}</p>
          </header>
          {children}
        </div>
      </main>
    </div>
  );
}
