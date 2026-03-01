'use client';

import { useState } from 'react';
import clsx from 'clsx';
import { ShieldCheckIcon, XMarkIcon } from '@heroicons/react/24/outline';
import type { ValidationDetails } from '@/lib/api';

interface Props {
  score?: number;
  details?: ValidationDetails;
}

export function GroundedScoreBadge({ score, details }: Props) {
  const [showDetails, setShowDetails] = useState(false);

  if (score === undefined) return null;

  // Backend may send 0–100 or legacy 0–1; normalise to 0–100 for display
  const displayScore = score <= 1 && score >= 0 && score !== 0 ? Math.round(score * 1000) / 10 : score;

  const color =
    displayScore >= 80
      ? 'text-emerald-400 bg-emerald-500/15 border-emerald-500/20'
      : displayScore >= 50
        ? 'text-amber-400 bg-amber-500/15 border-amber-500/20'
        : 'text-red-400 bg-red-500/15 border-red-500/20';

  const hoverSummary =
    details?.faithfulnessScore != null || details?.coverageScore != null || details?.clarityScore != null
      ? [
          details.faithfulnessScore != null && `Faithfulness ${details.faithfulnessScore}%`,
          details.coverageScore != null && `Coverage ${details.coverageScore}%`,
          details.clarityScore != null && `Clarity ${details.clarityScore}%`,
        ]
          .filter(Boolean)
          .join(' · ')
      : null;

  return (
    <>
      <button
        onClick={() => details && setShowDetails(true)}
        title={details ? (hoverSummary ? `${hoverSummary} — Click for full breakdown` : 'Click to see how this score was calculated') : undefined}
        className={clsx(
          'inline-flex items-center gap-1.5 px-2.5 py-1 rounded-full text-xs font-semibold border transition-all',
          color,
          details && 'cursor-pointer hover:opacity-80',
        )}
      >
        <ShieldCheckIcon className="w-3.5 h-3.5" />
        {displayScore}% grounded
      </button>

      {showDetails && details && (
        <>
          <div className="bottom-sheet-backdrop animate-fade-in" onClick={() => setShowDetails(false)} />
          <div className="bottom-sheet animate-slide-up">
            <div className="bottom-sheet-handle" />
            <div className="px-5 pb-6 pt-2 overflow-y-auto max-h-[75vh]">
              <div className="flex items-center justify-between mb-4">
                <h3 className="text-lg font-semibold text-slate-100">How we validate this score</h3>
                <button
                  onClick={() => setShowDetails(false)}
                  className="w-8 h-8 flex items-center justify-center rounded-full hover:bg-surface-800"
                >
                  <XMarkIcon className="w-5 h-5 text-surface-400" />
                </button>
              </div>

              <p className="text-sm text-surface-400 mb-4">
                The grounded score shows how much of the learning pack is supported by the source article. It is the average of three checks below.
              </p>

              <div className={clsx('text-3xl font-bold mb-5', displayScore >= 80 ? 'text-emerald-400' : displayScore >= 50 ? 'text-amber-400' : 'text-red-400')}>
                {(details.score <= 1 && details.score >= 0 ? Math.round(details.score * 1000) / 10 : details.score)}% overall
              </div>

              <p className="text-xs font-medium text-surface-500 uppercase tracking-wide mb-2">Validation criteria</p>
              <div className="space-y-3 mb-5">
                {details.checks.map((check, i) => (
                  <div key={i} className="flex items-start gap-3 p-3 rounded-xl bg-surface-800/50">
                    <span className={clsx('mt-0.5 text-lg flex-shrink-0', check.passed ? 'text-emerald-400' : 'text-red-400')}>
                      {check.passed ? '\u2713' : '\u2717'}
                    </span>
                    <div className="min-w-0">
                      <p className="text-sm font-medium text-slate-200">{check.name}</p>
                      <p className="text-xs text-surface-400 mt-0.5">{check.details}</p>
                    </div>
                  </div>
                ))}
              </div>

              {details.issues && details.issues.length > 0 && (
                <>
                  <p className="text-xs font-medium text-surface-500 uppercase tracking-wide mb-2">Issues found</p>
                  <ul className="space-y-2 mb-4">
                    {details.issues.map((issue, i) => (
                      <li key={i} className="text-xs text-surface-400 pl-3 border-l-2 border-amber-500/40">
                        {issue}
                      </li>
                    ))}
                  </ul>
                </>
              )}
            </div>
          </div>
        </>
      )}
    </>
  );
}
