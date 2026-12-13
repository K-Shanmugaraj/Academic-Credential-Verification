import type { ReactNode } from 'react';
import { Navbar } from './Navbar';
import { Footer } from './Footer';

interface PublicPageLayoutProps {
  children: ReactNode;
}

export function PublicPageLayout({ children }: PublicPageLayoutProps) {
  return (
    <div className="relative flex min-h-screen flex-col overflow-x-hidden bg-[#040a12] text-slate-100">
      <div
        aria-hidden="true"
        className="pointer-events-none fixed inset-0 bg-[radial-gradient(circle_at_12%_18%,rgba(16,185,129,0.08),transparent_42%),radial-gradient(circle_at_88%_14%,rgba(34,211,238,0.07),transparent_42%)]"
      />
      <Navbar />
      <main className="relative z-10 mx-auto flex w-[92%] max-w-[1500px] flex-1 flex-col py-10 md:py-14">
        {children}
      </main>
      <div className="relative z-10 mx-auto w-[92%] max-w-[1500px] pb-6">
        <Footer />
      </div>
    </div>
  );
}
