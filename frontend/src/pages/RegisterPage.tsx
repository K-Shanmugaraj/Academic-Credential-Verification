import { useState, type FormEvent } from 'react';
import {
  AlertCircle,
  Building2,
  CheckCircle2,
  GraduationCap,
  Loader2,
  ShieldCheck,
  UserPlus,
} from 'lucide-react';
import { Link, Navigate, useNavigate } from 'react-router-dom';
import { Navbar } from '../components/Navbar';
import { getDashboardPathForRole, useAuth } from '../context/AuthContext';
import {
  extractApiErrorMessage,
  submitInstitutionRequest,
} from '../services/api';
import type { PermittedSelfRegisterRole } from '../types/auth';

type RegistrationMode = 'SELF_SERVICE' | 'INSTITUTION_REQUEST';

export function RegisterPage() {
  const { user, isAuthenticated, register } = useAuth();
  const navigate = useNavigate();

  const [mode, setMode] = useState<RegistrationMode>('SELF_SERVICE');
  const [role, setRole] = useState<PermittedSelfRegisterRole>('STUDENT');
  const [fullName, setFullName] = useState('');
  const [email, setEmail] = useState('');
  const [organizationName, setOrganizationName] = useState('');
  const [password, setPassword] = useState('');
  const [confirmPassword, setConfirmPassword] = useState('');

  const [isSubmitting, setIsSubmitting] = useState(false);
  const [errorMessage, setErrorMessage] = useState<string | null>(null);
  const [successMessage, setSuccessMessage] = useState<string | null>(null);

  if (isAuthenticated && user) {
    return <Navigate to={getDashboardPathForRole(user.role)} replace />;
  }

  function handleModeChange(nextMode: RegistrationMode) {
    setMode(nextMode);
    setErrorMessage(null);
    setSuccessMessage(null);
  }

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setErrorMessage(null);
    setSuccessMessage(null);

    if (password.length < 8) {
      setErrorMessage('Password must be at least 8 characters long.');
      return;
    }
    if (password !== confirmPassword) {
      setErrorMessage('Passwords do not match.');
      return;
    }

    if (mode === 'INSTITUTION_REQUEST' && organizationName.trim().length < 2) {
      setErrorMessage('Institution name is required for onboarding applications.');
      return;
    }

    setIsSubmitting(true);
    try {
      if (mode === 'SELF_SERVICE') {
        const createdUser = await register({
          fullName: fullName.trim(),
          email: email.trim(),
          password,
          role,
          organizationName: organizationName.trim() || undefined,
        });
        navigate(getDashboardPathForRole(createdUser.role), { replace: true });
      } else {
        const response = await submitInstitutionRequest({
          fullName: fullName.trim(),
          email: email.trim(),
          password,
          organizationName: organizationName.trim(),
        });
        setSuccessMessage(
          `${response.message}. Account status: ${response.user.status}. You can sign in once an administrator approves your institution.`
        );
        setPassword('');
        setConfirmPassword('');
      }
    } catch (error) {
      setErrorMessage(extractApiErrorMessage(error));
    } finally {
      setIsSubmitting(false);
    }
  }

  return (
    <div className="min-h-screen bg-gradient-to-b from-slate-950 via-slate-900 to-slate-950 text-slate-100">
      <Navbar />

      <div className="mx-auto max-w-lg px-6 py-12">
        <div className="rounded-2xl border border-slate-800 bg-slate-900/80 p-8 shadow-xl">
          <div className="mb-6 flex items-center gap-3">
            <div className="rounded-xl bg-emerald-500/10 p-2.5 text-emerald-400">
              <UserPlus className="h-5 w-5" />
            </div>
            <div>
              <h1 className="text-xl font-bold text-white">Create an Account</h1>
              <p className="text-xs text-slate-400">
                Register as a Student or Verifier, or request Institution onboarding
              </p>
            </div>
          </div>

          <div className="mb-6 grid grid-cols-2 gap-2 rounded-xl border border-slate-800 bg-slate-950 p-1">
            <button
              type="button"
              onClick={() => handleModeChange('SELF_SERVICE')}
              className={`rounded-lg px-3 py-2 text-xs font-semibold transition ${
                mode === 'SELF_SERVICE'
                  ? 'bg-emerald-500 text-slate-950'
                  : 'text-slate-300 hover:text-white'
              }`}
            >
              Student / Verifier
            </button>
            <button
              type="button"
              onClick={() => handleModeChange('INSTITUTION_REQUEST')}
              className={`rounded-lg px-3 py-2 text-xs font-semibold transition ${
                mode === 'INSTITUTION_REQUEST'
                  ? 'bg-amber-400 text-slate-950'
                  : 'text-slate-300 hover:text-white'
              }`}
            >
              Institution Request
            </button>
          </div>

          {mode === 'INSTITUTION_REQUEST' && (
            <div className="mb-5 rounded-xl border border-amber-500/30 bg-amber-500/10 p-3.5 text-xs leading-relaxed text-amber-200">
              <strong className="font-semibold">Controlled Provisioning Policy:</strong>{' '}
              Academic institutions cannot become trusted credential issuers by public
              self-registration alone. Submitting this form creates a{' '}
              <code>PENDING_APPROVAL</code> application that must be verified and approved
              before login is enabled.
            </div>
          )}

          {errorMessage && (
            <div
              role="alert"
              className="mb-5 flex items-start gap-2.5 rounded-xl border border-rose-500/30 bg-rose-950/40 p-3.5 text-sm text-rose-200"
            >
              <AlertCircle className="mt-0.5 h-4 w-4 shrink-0 text-rose-400" />
              <span>{errorMessage}</span>
            </div>
          )}

          {successMessage && (
            <div
              role="status"
              className="mb-5 flex items-start gap-2.5 rounded-xl border border-emerald-500/30 bg-emerald-950/40 p-3.5 text-sm text-emerald-200"
            >
              <CheckCircle2 className="mt-0.5 h-4 w-4 shrink-0 text-emerald-400" />
              <span>{successMessage}</span>
            </div>
          )}

          <form onSubmit={handleSubmit} className="space-y-4">
            {mode === 'SELF_SERVICE' && (
              <div>
                <span className="mb-2 block text-xs font-medium text-slate-300">
                  Permitted Account Role
                </span>
                <div className="grid grid-cols-2 gap-3">
                  <button
                    type="button"
                    onClick={() => setRole('STUDENT')}
                    className={`flex items-center gap-2 rounded-xl border p-3 text-left text-xs transition ${
                      role === 'STUDENT'
                        ? 'border-emerald-500 bg-emerald-500/10 text-white'
                        : 'border-slate-700 bg-slate-950 text-slate-300 hover:border-slate-600'
                    }`}
                  >
                    <GraduationCap className="h-4 w-4 shrink-0 text-emerald-400" />
                    <div>
                      <div className="font-semibold">Student</div>
                      <div className="text-[11px] text-slate-400">Credential holder</div>
                    </div>
                  </button>

                  <button
                    type="button"
                    onClick={() => setRole('VERIFIER')}
                    className={`flex items-center gap-2 rounded-xl border p-3 text-left text-xs transition ${
                      role === 'VERIFIER'
                        ? 'border-emerald-500 bg-emerald-500/10 text-white'
                        : 'border-slate-700 bg-slate-950 text-slate-300 hover:border-slate-600'
                    }`}
                  >
                    <ShieldCheck className="h-4 w-4 shrink-0 text-sky-400" />
                    <div>
                      <div className="font-semibold">Verifier</div>
                      <div className="text-[11px] text-slate-400">Employer / auditor</div>
                    </div>
                  </button>
                </div>
              </div>
            )}

            <div>
              <label htmlFor="reg-name" className="mb-1.5 block text-xs font-medium text-slate-300">
                {mode === 'INSTITUTION_REQUEST' ? 'Registrar / Contact Full Name' : 'Full Name'}
              </label>
              <input
                id="reg-name"
                type="text"
                required
                value={fullName}
                onChange={(e) => setFullName(e.target.value)}
                placeholder="Jane Doe"
                className="w-full rounded-lg border border-slate-700 bg-slate-950 px-3.5 py-2.5 text-sm text-white placeholder-slate-500 focus:border-emerald-500 focus:outline-none"
              />
            </div>

            <div>
              <label htmlFor="reg-email" className="mb-1.5 block text-xs font-medium text-slate-300">
                Email Address
              </label>
              <input
                id="reg-email"
                type="email"
                autoComplete="email"
                required
                value={email}
                onChange={(e) => setEmail(e.target.value)}
                placeholder="jane@university.edu"
                className="w-full rounded-lg border border-slate-700 bg-slate-950 px-3.5 py-2.5 text-sm text-white placeholder-slate-500 focus:border-emerald-500 focus:outline-none"
              />
            </div>

            {(mode === 'INSTITUTION_REQUEST' || role === 'VERIFIER') && (
              <div>
                <label htmlFor="reg-org" className="mb-1.5 block text-xs font-medium text-slate-300">
                  <span className="inline-flex items-center gap-1.5">
                    <Building2 className="h-3.5 w-3.5 text-slate-400" />
                    {mode === 'INSTITUTION_REQUEST'
                      ? 'Institution Name (Required)'
                      : 'Organization Name (Optional)'}
                  </span>
                </label>
                <input
                  id="reg-org"
                  type="text"
                  required={mode === 'INSTITUTION_REQUEST'}
                  value={organizationName}
                  onChange={(e) => setOrganizationName(e.target.value)}
                  placeholder={
                    mode === 'INSTITUTION_REQUEST'
                      ? 'National Institute of Technology'
                      : 'Acme Verification Corp'
                  }
                  className="w-full rounded-lg border border-slate-700 bg-slate-950 px-3.5 py-2.5 text-sm text-white placeholder-slate-500 focus:border-emerald-500 focus:outline-none"
                />
              </div>
            )}

            <div className="grid gap-4 sm:grid-cols-2">
              <div>
                <label htmlFor="reg-password" className="mb-1.5 block text-xs font-medium text-slate-300">
                  Password (min 8 chars)
                </label>
                <input
                  id="reg-password"
                  type="password"
                  autoComplete="new-password"
                  required
                  minLength={8}
                  maxLength={72}
                  value={password}
                  onChange={(e) => setPassword(e.target.value)}
                  placeholder="••••••••"
                  className="w-full rounded-lg border border-slate-700 bg-slate-950 px-3.5 py-2.5 text-sm text-white placeholder-slate-500 focus:border-emerald-500 focus:outline-none"
                />
              </div>

              <div>
                <label htmlFor="reg-confirm" className="mb-1.5 block text-xs font-medium text-slate-300">
                  Confirm Password
                </label>
                <input
                  id="reg-confirm"
                  type="password"
                  autoComplete="new-password"
                  required
                  minLength={8}
                  maxLength={72}
                  value={confirmPassword}
                  onChange={(e) => setConfirmPassword(e.target.value)}
                  placeholder="••••••••"
                  className="w-full rounded-lg border border-slate-700 bg-slate-950 px-3.5 py-2.5 text-sm text-white placeholder-slate-500 focus:border-emerald-500 focus:outline-none"
                />
              </div>
            </div>

            <button
              type="submit"
              disabled={isSubmitting}
              className="mt-2 flex w-full items-center justify-center gap-2 rounded-lg bg-emerald-500 px-4 py-2.5 text-sm font-semibold text-slate-950 transition hover:bg-emerald-400 disabled:cursor-not-allowed disabled:opacity-60"
            >
              {isSubmitting ? (
                <>
                  <Loader2 className="h-4 w-4 animate-spin" />
                  {mode === 'SELF_SERVICE' ? 'Creating account...' : 'Submitting request...'}
                </>
              ) : mode === 'SELF_SERVICE' ? (
                'Create Account'
              ) : (
                'Submit Institution Request'
              )}
            </button>
          </form>

          <p className="mt-6 text-center text-xs text-slate-400">
            Already have an active account?{' '}
            <Link to="/login" className="font-medium text-emerald-400 hover:text-emerald-300">
              Sign in here
            </Link>
          </p>
        </div>
      </div>
    </div>
  );
}
