import type { AccountStatus, Role } from '../types/auth';

const STATUS_STYLES: Record<AccountStatus, string> = {
  ACTIVE: 'border-emerald-500/30 bg-emerald-500/10 text-emerald-300',
  PENDING_APPROVAL: 'border-amber-500/30 bg-amber-500/10 text-amber-300',
  REJECTED: 'border-rose-500/30 bg-rose-500/10 text-rose-300',
  SUSPENDED: 'border-slate-500/40 bg-slate-700/40 text-slate-300',
};

const ROLE_STYLES: Record<Role, string> = {
  ADMIN: 'border-purple-500/30 bg-purple-500/10 text-purple-300',
  INSTITUTION: 'border-amber-500/30 bg-amber-500/10 text-amber-300',
  STUDENT: 'border-emerald-500/30 bg-emerald-500/10 text-emerald-300',
  VERIFIER: 'border-sky-500/30 bg-sky-500/10 text-sky-300',
};

export function StatusBadge({ status }: { status: AccountStatus }) {
  return (
    <span
      className={`inline-flex items-center rounded-full border px-2.5 py-0.5 font-mono text-[11px] font-medium ${STATUS_STYLES[status]}`}
    >
      {status}
    </span>
  );
}

export function RoleBadge({ role }: { role: Role }) {
  return (
    <span
      className={`inline-flex items-center rounded-md border px-2 py-0.5 font-mono text-[11px] font-semibold ${ROLE_STYLES[role]}`}
    >
      {role}
    </span>
  );
}
