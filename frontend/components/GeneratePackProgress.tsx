'use client';

import { useState, useEffect, useCallback, useRef } from 'react';
import { ops, type PipelineStatus } from '@/lib/api';
import clsx from 'clsx';

const PIPELINE_STEPS = [
  { step: 1, label: 'Extracting article' },
  { step: 2, label: 'Chunking content' },
  { step: 3, label: 'Generating embeddings' },
  { step: 4, label: 'Creating learning pack' },
  { step: 5, label: 'Verifying accuracy' },
  { step: 6, label: 'Detecting key terms' },
  { step: 7, label: 'Generating quiz' },
];

interface Props {
  articleId: string;
  onComplete: () => void;
  onError: (msg: string) => void;
}

export function GeneratePackProgress({ articleId, onComplete, onError }: Props) {
  const [status, setStatus] = useState<PipelineStatus | null>(null);
  const [started, setStarted] = useState(false);
  const [elapsedSec, setElapsedSec] = useState(0);
  const pollRef = useRef<ReturnType<typeof setInterval> | null>(null);
  const timerRef = useRef<ReturnType<typeof setInterval> | null>(null);
  const startedRef = useRef(false);

  const startPipeline = useCallback(async () => {
    if (startedRef.current) return;
    startedRef.current = true;
    setStarted(true);
    setElapsedSec(0);
    setStatus(null);

    try {
      await ops.rebuild(articleId);
    } catch (err) {
      onError((err as { detail?: string })?.detail || 'Failed to start generation.');
      startedRef.current = false;
      setStarted(false);
      return;
    }

    // Start elapsed timer
    timerRef.current = setInterval(() => {
      setElapsedSec((prev) => prev + 1);
    }, 1000);

    // Poll status every 2 seconds
    pollRef.current = setInterval(async () => {
      try {
        const s = await ops.getStatus(articleId);
        setStatus(s);

        if (s.done) {
          cleanup();
          onComplete();
        } else if (s.failed) {
          cleanup();
          onError('Pipeline failed. Check backend logs for details.');
        }
      } catch {
        // Keep polling, API might be busy
      }
    }, 2000);
  }, [articleId, onComplete, onError]);

  const cleanup = useCallback(() => {
    if (pollRef.current) {
      clearInterval(pollRef.current);
      pollRef.current = null;
    }
    if (timerRef.current) {
      clearInterval(timerRef.current);
      timerRef.current = null;
    }
  }, []);

  useEffect(() => {
    return cleanup;
  }, [cleanup]);

  const currentStep = status?.step ?? 0;
  const progressPct = status ? Math.round((currentStep / status.totalSteps) * 100) : 0;

  const formatTime = (sec: number) => {
    const m = Math.floor(sec / 60);
    const s = sec % 60;
    return m > 0 ? `${m}m ${s}s` : `${s}s`;
  };

  if (!started) {
    return (
      <div className="text-center py-12 px-4">
        <div className="w-16 h-16 bg-surface-800 rounded-2xl flex items-center justify-center mx-auto mb-4">
          <span className="text-3xl">&#x1F4E6;</span>
        </div>
        <h3 className="text-base font-semibold text-slate-200 mb-2">No Learning Pack Yet</h3>
        <p className="text-surface-400 text-sm mb-2 max-w-sm mx-auto">
          Generate a full summary with explanations, keyword hover definitions,
          implementation examples, and an e-commerce scenario.
        </p>
        <p className="text-surface-500 text-xs mb-5 max-w-sm mx-auto">
          Takes about 1-2 minutes. Requires OpenAI API key.
        </p>
        <button
          onClick={startPipeline}
          className="btn-primary text-sm py-2.5 px-6"
        >
          Generate Learning Pack
        </button>
      </div>
    );
  }

  return (
    <div className="py-8 px-4">
      <div className="max-w-sm mx-auto">
        {/* Header */}
        <div className="text-center mb-6">
          <div className="w-12 h-12 bg-brand-600/20 rounded-xl flex items-center justify-center mx-auto mb-3">
            <span className="text-2xl animate-pulse">&#x2728;</span>
          </div>
          <h3 className="text-base font-semibold text-slate-200 mb-1">
            {status?.done ? 'Generation Complete!' : 'Generating Learning Pack...'}
          </h3>
          <p className="text-surface-500 text-xs">
            Elapsed: {formatTime(elapsedSec)}
          </p>
        </div>

        {/* Progress bar */}
        <div className="mb-5">
          <div className="flex items-center justify-between mb-1.5">
            <span className="text-xs font-medium text-surface-400">
              {status?.stepLabel || 'Starting...'}
            </span>
            <span className="text-xs font-semibold text-brand-400">{progressPct}%</span>
          </div>
          <div className="w-full h-2 bg-surface-800 rounded-full overflow-hidden">
            <div
              className="h-full bg-gradient-to-r from-brand-600 to-brand-400 rounded-full transition-all duration-700 ease-out"
              style={{ width: `${Math.max(progressPct, 3)}%` }}
            />
          </div>
        </div>

        {/* Steps list */}
        <div className="space-y-2">
          {PIPELINE_STEPS.map(({ step, label }) => {
            const isActive = currentStep === step;
            const isComplete = currentStep > step || status?.done;
            const isPending = currentStep < step;

            return (
              <div
                key={step}
                className={clsx(
                  'flex items-center gap-3 px-3 py-2 rounded-lg transition-colors duration-300',
                  isActive && 'bg-brand-600/10 border border-brand-500/20',
                  isComplete && 'opacity-100',
                  isPending && 'opacity-40',
                )}
              >
                <div className={clsx(
                  'w-6 h-6 rounded-full flex items-center justify-center flex-shrink-0 text-xs font-bold transition-colors',
                  isComplete ? 'bg-emerald-500/20 text-emerald-400' :
                  isActive ? 'bg-brand-600/30 text-brand-400' :
                  'bg-surface-800 text-surface-500',
                )}>
                  {isComplete ? (
                    <svg className="w-3.5 h-3.5" fill="none" viewBox="0 0 24 24" stroke="currentColor" strokeWidth={3}>
                      <path strokeLinecap="round" strokeLinejoin="round" d="M5 13l4 4L19 7" />
                    </svg>
                  ) : (
                    step
                  )}
                </div>
                <span className={clsx(
                  'text-sm',
                  isComplete ? 'text-emerald-400/80' :
                  isActive ? 'text-slate-200 font-medium' :
                  'text-surface-500',
                )}>
                  {label}
                </span>
                {isActive && (
                  <div className="ml-auto">
                    <div className="w-4 h-4 border-2 border-brand-400 border-t-transparent rounded-full animate-spin" />
                  </div>
                )}
              </div>
            );
          })}
        </div>
      </div>
    </div>
  );
}
