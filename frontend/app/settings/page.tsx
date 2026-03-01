'use client';

import { useState, useEffect } from 'react';
import { useRouter } from 'next/navigation';
import {
  ArrowRightOnRectangleIcon,
  ArrowPathIcon,
  BookOpenIcon,
  ShieldCheckIcon,
  QrCodeIcon,
} from '@heroicons/react/24/outline';
import { useAuthStore } from '@/lib/auth';
import { useAppStore } from '@/lib/store';
import { ops, auth as authApi } from '@/lib/api';
import { Header } from '@/components/Header';
import clsx from 'clsx';

export default function SettingsPage() {
  const { user, logout } = useAuthStore();
  const { includeKnowledgeBase, setIncludeKnowledgeBase } = useAppStore();
  const router = useRouter();
  const [refreshing, setRefreshing] = useState(false);
  const [refreshMsg, setRefreshMsg] = useState<string | null>(null);
  const [processing, setProcessing] = useState(false);
  const [processMsg, setProcessMsg] = useState<string | null>(null);
  const [twoFaEnabled, setTwoFaEnabled] = useState<boolean | null>(null);
  const [twoFaSetup, setTwoFaSetup] = useState<{ secret: string; qrCodeUrl: string } | null>(null);
  const [twoFaCode, setTwoFaCode] = useState('');
  const [twoFaMsg, setTwoFaMsg] = useState<string | null>(null);
  const [twoFaLoading, setTwoFaLoading] = useState(false);

  const handleLogout = () => {
    logout();
    router.replace('/login');
  };

  const handleRefresh = async () => {
    setRefreshing(true);
    setRefreshMsg(null);
    try {
      const res = await ops.refresh();
      setRefreshMsg(`Refreshed: ${res.newArticles ?? 0} new articles`);
    } catch {
      setRefreshMsg('Failed to refresh articles');
    } finally {
      setRefreshing(false);
    }
  };

  const handleProcessPending = async () => {
    setProcessing(true);
    setProcessMsg(null);
    try {
      const res = await ops.processPending();
      setProcessMsg(`Processed ${res.processed}/${res.total} articles (learning packs, terms, quiz).`);
    } catch {
      setProcessMsg('Failed. Ensure OPENAI_API_KEY is set in backend .env');
    } finally {
      setProcessing(false);
    }
  };

  const handleStart2fa = async () => {
    setTwoFaMsg(null);
    setTwoFaSetup(null);
    setTwoFaLoading(true);
    try {
      const res = await authApi.setup2fa();
      setTwoFaSetup({ secret: res.secret, qrCodeUrl: res.qr_code_url });
    } catch (err: unknown) {
      const e = err as { detail?: string; message?: string };
      setTwoFaMsg(e.detail ?? e.message ?? 'Failed to start 2FA setup');
    } finally {
      setTwoFaLoading(false);
    }
  };

  const handleVerify2faSetup = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!twoFaCode.trim() || twoFaCode.length !== 6) {
      setTwoFaMsg('Enter the 6-digit code from your app');
      return;
    }
    setTwoFaLoading(true);
    setTwoFaMsg(null);
    try {
      await authApi.verify2faSetup(twoFaCode.trim());
      setTwoFaSetup(null);
      setTwoFaCode('');
      setTwoFaEnabled(true);
    } catch (err: unknown) {
      const e = err as { detail?: string; message?: string };
      setTwoFaMsg(e.detail ?? e.message ?? 'Invalid code');
    } finally {
      setTwoFaLoading(false);
    }
  };

  const handleDisable2fa = async () => {
    setTwoFaLoading(true);
    setTwoFaMsg(null);
    try {
      await authApi.disable2fa();
      setTwoFaEnabled(false);
      setTwoFaSetup(null);
    } catch (err: unknown) {
      const e = err as { detail?: string; message?: string };
      setTwoFaMsg(e.detail ?? e.message ?? 'Failed to disable 2FA');
    } finally {
      setTwoFaLoading(false);
    }
  };

  useEffect(() => {
    authApi.get2faStatus().then((res) => setTwoFaEnabled(res.enabled)).catch(() => setTwoFaEnabled(false));
  }, []);

  return (
    <>
      <Header title="Settings" />

      <div className="px-4 py-6 max-w-2xl mx-auto safe-pb space-y-6">
        {/* User info */}
        <div className="card p-4">
          <h3 className="text-xs font-semibold text-surface-500 uppercase tracking-wider mb-3">
            Account
          </h3>
          <div className="flex items-center gap-3">
            <div className="w-10 h-10 bg-brand-600/20 rounded-full flex items-center justify-center">
              <span className="text-brand-400 font-semibold text-sm">
                {user?.email?.[0]?.toUpperCase() || '?'}
              </span>
            </div>
            <div className="min-w-0 flex-1">
              <p className="text-sm font-medium text-slate-200 truncate">{user?.email || 'Unknown'}</p>
              <p className="text-xs text-surface-500">Signed in</p>
            </div>
          </div>
        </div>

        {/* Two-factor authentication */}
        <div className="card p-4">
          <h3 className="text-xs font-semibold text-surface-500 uppercase tracking-wider mb-3">
            Security
          </h3>
          <div className="flex items-center gap-3 mb-3">
            <ShieldCheckIcon className="w-5 h-5 text-surface-400 flex-shrink-0" />
            <div>
              <p className="text-sm font-medium text-slate-200">Two-factor authentication (2FA)</p>
              <p className="text-xs text-surface-500">
                {twoFaEnabled === null ? 'Loading...' : twoFaEnabled ? 'Enabled — use your authenticator app at login' : 'Add an extra layer of security with Google Authenticator or any TOTP app'}
              </p>
            </div>
          </div>
          {twoFaMsg && (
            <div className="mb-3 px-3 py-2 rounded-lg bg-red-500/10 border border-red-500/20">
              <p className="text-sm text-red-400">{twoFaMsg}</p>
            </div>
          )}
          {twoFaSetup ? (
            <div className="space-y-4">
              <p className="text-sm text-surface-400">Scan this QR code with your authenticator app, or enter the secret manually:</p>
              <div className="flex flex-wrap gap-4 items-start">
                <img
                  src={`https://api.qrserver.com/v1/create-qr-code/?size=180x180&data=${encodeURIComponent(twoFaSetup.qrCodeUrl)}`}
                  alt="QR code for 2FA"
                  className="rounded-lg border border-surface-600"
                />
                <div className="min-w-0 flex-1">
                  <p className="text-xs text-surface-500 mb-1">Secret key (manual entry):</p>
                  <code className="text-xs text-surface-300 break-all bg-surface-800 px-2 py-1.5 rounded block">
                    {twoFaSetup.secret}
                  </code>
                </div>
              </div>
              <form onSubmit={handleVerify2faSetup} className="flex gap-2 flex-wrap items-end">
                <div className="min-w-[120px]">
                  <label htmlFor="2fa-code" className="block text-xs text-surface-500 mb-1">Enter 6-digit code</label>
                  <input
                    id="2fa-code"
                    type="text"
                    inputMode="numeric"
                    maxLength={6}
                    value={twoFaCode}
                    onChange={(e) => setTwoFaCode(e.target.value.replace(/\D/g, ''))}
                    placeholder="000000"
                    className="input-base w-full"
                  />
                </div>
                <button type="submit" disabled={twoFaLoading} className="btn-primary">
                  {twoFaLoading ? 'Verifying...' : 'Enable 2FA'}
                </button>
                <button
                  type="button"
                  onClick={() => { setTwoFaSetup(null); setTwoFaCode(''); setTwoFaMsg(null); }}
                  className="text-sm text-surface-500 hover:text-surface-300"
                >
                  Cancel
                </button>
              </form>
            </div>
          ) : (
            <div className="flex gap-2">
              {!twoFaEnabled && (
                <button
                  onClick={handleStart2fa}
                  disabled={twoFaLoading}
                  className="flex items-center gap-2 px-3 py-2 rounded-lg bg-brand-600 hover:bg-brand-500 text-white text-sm font-medium"
                >
                  <QrCodeIcon className="w-4 h-4" />
                  {twoFaLoading ? 'Starting...' : 'Enable 2FA'}
                </button>
              )}
              {twoFaEnabled && (
                <button
                  onClick={handleDisable2fa}
                  disabled={twoFaLoading}
                  className="px-3 py-2 rounded-lg border border-red-500/30 text-red-400 hover:bg-red-500/10 text-sm font-medium"
                >
                  {twoFaLoading ? 'Disabling...' : 'Disable 2FA'}
                </button>
              )}
            </div>
          )}
        </div>

        {/* Chat settings */}
        <div className="card p-4">
          <h3 className="text-xs font-semibold text-surface-500 uppercase tracking-wider mb-3">
            Chat
          </h3>
          <div className="flex items-center justify-between">
            <div className="flex items-center gap-3 min-w-0 flex-1">
              <BookOpenIcon className="w-5 h-5 text-surface-400 flex-shrink-0" />
              <div className="min-w-0">
                <p className="text-sm font-medium text-slate-200">Knowledge Base</p>
                <p className="text-xs text-surface-500">Include all read articles in chat context</p>
              </div>
            </div>
            <button
              onClick={() => setIncludeKnowledgeBase(!includeKnowledgeBase)}
              className={clsx(
                'relative w-11 h-6 rounded-full transition-colors flex-shrink-0',
                includeKnowledgeBase ? 'bg-brand-600' : 'bg-surface-700',
              )}
            >
              <span
                className={clsx(
                  'absolute top-0.5 left-0.5 w-5 h-5 bg-white rounded-full transition-transform shadow-sm',
                  includeKnowledgeBase && 'translate-x-5',
                )}
              />
            </button>
          </div>
        </div>

        {/* Operations */}
        <div className="card p-4">
          <h3 className="text-xs font-semibold text-surface-500 uppercase tracking-wider mb-3">
            Data
          </h3>
          <button
            onClick={handleRefresh}
            disabled={refreshing}
            className="flex items-center gap-3 w-full py-2 text-left"
          >
            <ArrowPathIcon className={clsx('w-5 h-5 text-surface-400', refreshing && 'animate-spin')} />
            <div>
              <p className="text-sm font-medium text-slate-200">
                {refreshing ? 'Refreshing...' : 'Refresh Articles'}
              </p>
              <p className="text-xs text-surface-500">Fetch new articles from sources</p>
            </div>
          </button>
          <button
            onClick={handleProcessPending}
            disabled={processing}
            className="flex items-center gap-3 w-full py-2 text-left mt-2"
          >
            <ArrowPathIcon className={clsx('w-5 h-5 text-surface-400', processing && 'animate-spin')} />
            <div>
              <p className="text-sm font-medium text-slate-200">
                {processing ? 'Processing...' : 'Process Pending Articles'}
              </p>
              <p className="text-xs text-surface-500">Generate summaries, terms, quiz (needs OpenAI)</p>
            </div>
          </button>
          {refreshMsg && (
            <p className="text-xs text-surface-400 mt-2 ml-8">{refreshMsg}</p>
          )}
          {processMsg && (
            <p className="text-xs text-surface-400 mt-2 ml-8">{processMsg}</p>
          )}
        </div>

        {/* Logout */}
        <button
          onClick={handleLogout}
          className="card w-full p-4 flex items-center gap-3 text-left hover:border-red-500/30 transition-colors"
        >
          <ArrowRightOnRectangleIcon className="w-5 h-5 text-red-400" />
          <p className="text-sm font-medium text-red-400">Sign Out</p>
        </button>

        {/* Version */}
        <p className="text-center text-xs text-surface-600 pt-4">
          System Design Daily v1.0.0
        </p>
      </div>
    </>
  );
}
