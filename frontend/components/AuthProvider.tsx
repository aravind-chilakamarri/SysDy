'use client';

import { useEffect } from 'react';
import { usePathname, useRouter } from 'next/navigation';
import { useAuthStore } from '@/lib/auth';

const publicPaths = ['/login', '/register'];

export function AuthProvider({ children }: { children: React.ReactNode }) {
  const { initialize, isLoading, isAuthenticated } = useAuthStore();
  const pathname = usePathname();
  const router = useRouter();
  const isPublic = publicPaths.some((p) => pathname.startsWith(p));

  useEffect(() => {
    initialize();
  }, [initialize]);

  useEffect(() => {
    if (isLoading) return;

    if (!isAuthenticated && !isPublic) {
      router.replace(`/login?redirect=${encodeURIComponent(pathname)}`);
    }

    if (isAuthenticated && isPublic) {
      router.replace('/today');
    }
  }, [isLoading, isAuthenticated, pathname, router]);

  // Also sync cookie for middleware SSR check
  useEffect(() => {
    const token = typeof window !== 'undefined' ? localStorage.getItem('sdd_token') : null;
    if (token) {
      document.cookie = `sdd_token=${token};path=/;max-age=${60 * 60 * 24 * 30};SameSite=Lax`;
    } else {
      document.cookie = 'sdd_token=;path=/;max-age=0';
    }
  }, [isAuthenticated]);

  // On login/register, show form immediately—don't block on auth check
  if (isPublic) {
    return <>{children}</>;
  }

  if (isLoading) {
    return (
      <div className="flex items-center justify-center min-h-screen bg-surface-950">
        <div className="flex flex-col items-center gap-3">
          <div className="w-10 h-10 border-2 border-brand-500 border-t-transparent rounded-full animate-spin" />
          <p className="text-surface-400 text-sm">Loading...</p>
        </div>
      </div>
    );
  }

  return <>{children}</>;
}
