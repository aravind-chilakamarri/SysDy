'use client';

import { useState, FormEvent } from 'react';
import { useRouter, useSearchParams } from 'next/navigation';
import Link from 'next/link';
import { useAuthStore } from '@/lib/auth';

export default function LoginPage() {
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [totpCode, setTotpCode] = useState('');
  const [error, setError] = useState('');
  const [loading, setLoading] = useState(false);
  const { login, verifyTotp, needsTotp, clearTotpPending } = useAuthStore();
  const router = useRouter();
  const searchParams = useSearchParams();

  const handlePasswordSubmit = async (e: FormEvent) => {
    e.preventDefault();
    if (!email || !password) {
      setError('Please fill in all fields');
      return;
    }
    setLoading(true);
    setError('');
    try {
      const result = await login(email, password);
      if (result === 'requires_totp') return;
      const redirect = searchParams.get('redirect') || '/today';
      router.replace(redirect);
    } catch (err: unknown) {
      const apiErr = err as { detail?: string; message?: string };
      setError(apiErr.detail ?? apiErr.message ?? 'Invalid email or password');
    } finally {
      setLoading(false);
    }
  };

  const handleTotpSubmit = async (e: FormEvent) => {
    e.preventDefault();
    if (!totpCode || totpCode.length !== 6) {
      setError('Enter the 6-digit code from your app');
      return;
    }
    setLoading(true);
    setError('');
    try {
      await verifyTotp(totpCode);
      const redirect = searchParams.get('redirect') || '/today';
      router.replace(redirect);
    } catch (err: unknown) {
      const apiErr = err as { detail?: string; message?: string };
      setError(apiErr.detail ?? apiErr.message ?? 'Invalid code');
    } finally {
      setLoading(false);
    }
  };

  const showTotpStep = needsTotp;

  return (
    <div className="min-h-screen flex flex-col items-center justify-center px-6 py-12 bg-surface-950">
      <div className="text-center mb-10">
        <div className="w-16 h-16 bg-brand-600/20 rounded-2xl flex items-center justify-center mx-auto mb-4 border border-brand-500/20">
          <span className="text-3xl">&#x1F4D0;</span>
        </div>
        <h1 className="text-2xl font-bold text-slate-100">System Design Daily</h1>
        <p className="text-surface-400 text-sm mt-1">Master system design, one article at a time</p>
      </div>

      {showTotpStep ? (
        <>
          <p className="text-surface-300 text-sm mb-4 text-center max-w-sm">
            Open your authenticator app (e.g. Google Authenticator) and enter the 6-digit code for this account.
          </p>
          <form onSubmit={handleTotpSubmit} className="w-full max-w-sm space-y-4">
            <div>
              <label htmlFor="totp" className="block text-sm font-medium text-surface-300 mb-1.5">
                Verification code
              </label>
              <input
                id="totp"
                type="text"
                inputMode="numeric"
                pattern="[0-9]*"
                maxLength={6}
                value={totpCode}
                onChange={(e) => setTotpCode(e.target.value.replace(/\D/g, ''))}
                placeholder="000000"
                className="input-base text-center text-lg tracking-widest"
                autoComplete="one-time-code"
                autoFocus
              />
            </div>
            {error && (
              <div className="bg-red-500/10 border border-red-500/20 rounded-xl px-4 py-3">
                <p className="text-sm text-red-400">{error}</p>
              </div>
            )}
            <button type="submit" disabled={loading} className="btn-primary w-full mt-2">
              {loading ? (
                <span className="flex items-center justify-center gap-2">
                  <span className="w-4 h-4 border-2 border-white/30 border-t-white rounded-full animate-spin" />
                  Verifying...
                </span>
              ) : (
                'Verify'
              )}
            </button>
          </form>
          <button
            type="button"
            onClick={() => { clearTotpPending(); setError(''); setTotpCode(''); }}
            className="mt-4 text-sm text-surface-500 hover:text-surface-300"
          >
            ← Back to sign in
          </button>
        </>
      ) : (
        <>
          <form onSubmit={handlePasswordSubmit} className="w-full max-w-sm space-y-4">
            <div>
              <label htmlFor="email" className="block text-sm font-medium text-surface-300 mb-1.5">
                Email
              </label>
              <input
                id="email"
                type="email"
                value={email}
                onChange={(e) => setEmail(e.target.value)}
                placeholder="you@example.com"
                className="input-base"
                autoComplete="email"
                autoFocus
              />
            </div>
            <div>
              <label htmlFor="password" className="block text-sm font-medium text-surface-300 mb-1.5">
                Password
              </label>
              <input
                id="password"
                type="password"
                value={password}
                onChange={(e) => setPassword(e.target.value)}
                placeholder="Enter your password"
                className="input-base"
                autoComplete="current-password"
              />
            </div>
            {error && (
              <div className="bg-red-500/10 border border-red-500/20 rounded-xl px-4 py-3">
                <p className="text-sm text-red-400">{error}</p>
              </div>
            )}
            <button type="submit" disabled={loading} className="btn-primary w-full mt-2">
              {loading ? (
                <span className="flex items-center justify-center gap-2">
                  <span className="w-4 h-4 border-2 border-white/30 border-t-white rounded-full animate-spin" />
                  Signing in...
                </span>
              ) : (
                'Sign In'
              )}
            </button>
          </form>
          <p className="mt-6 text-sm text-surface-500">
            Don&apos;t have an account?{' '}
            <Link href="/register" className="text-brand-400 font-medium hover:text-brand-300 transition-colors">
              Sign up
            </Link>
          </p>
        </>
      )}
    </div>
  );
}
