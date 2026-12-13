import { ShieldAlert } from 'lucide-react';
import { Link } from 'react-router-dom';
import { Navbar } from '../components/Navbar';
import { getDashboardPathForRole, useAuth } from '../context/AuthContext';

export function UnauthorizedPage() {
  const { user } = useAuth();

  return (
    <div className="min-h-screen bg-gradient-to-b from-slate-950 via-slate-900 to-slate-950 text-slate-100">
      <Navbar />

      <div className="mx-auto max-w-lg px-6 py-20 text-center">
        <div className="rounded-2xl border border-rose-500/30 bg-slate-900/80 p-8 shadow-xl">
          <div className="mx-auto mb-4 inline-flex rounded-xl bg-rose-500/10 p-3 text-rose-400">
            <ShieldAlert className="h-7 w-7" />
          </div>
          <h1 className="text-2xl font-bold text-white">Access Restricted</h1>
          <p className="mt-2 text-sm text-slate-300">
            Your current role does not have permission to view that workspace.
          </p>

          <div className="mt-6 flex justify-center gap-3">
            {user ? (
              <Link
                to={getDashboardPathForRole(user.role)}
                className="rounded-lg bg-emerald-500 px-4 py-2 text-sm font-semibold text-slate-950 transition hover:bg-emerald-400"
              >
                Go to My Dashboard
              </Link>
            ) : (
              <Link
                to="/login"
                className="rounded-lg bg-emerald-500 px-4 py-2 text-sm font-semibold text-slate-950 transition hover:bg-emerald-400"
              >
                Sign In
              </Link>
            )}
            <Link
              to="/"
              className="rounded-lg border border-slate-700 bg-slate-800 px-4 py-2 text-sm font-medium text-slate-200 transition hover:bg-slate-700"
            >
              Home
            </Link>
          </div>
        </div>
      </div>
    </div>
  );
}
