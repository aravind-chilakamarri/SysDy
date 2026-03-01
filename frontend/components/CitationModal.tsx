'use client';

import { useEffect, useState } from 'react';
import { XMarkIcon, ArrowTopRightOnSquareIcon } from '@heroicons/react/24/outline';
import type { Citation } from '@/lib/api';

interface Props {
  citation: Citation | null;
  onClose: () => void;
}

export function CitationModal({ citation, onClose }: Props) {
  const [isVisible, setIsVisible] = useState(false);

  useEffect(() => {
    if (citation) {
      requestAnimationFrame(() => setIsVisible(true));
    } else {
      setIsVisible(false);
    }
  }, [citation]);

  const handleClose = () => {
    setIsVisible(false);
    setTimeout(onClose, 200);
  };

  if (!citation) return null;

  return (
    <>
      <div
        className={`fixed inset-0 bg-black/50 z-40 backdrop-blur-sm transition-opacity duration-200 ${isVisible ? 'opacity-100' : 'opacity-0'}`}
        onClick={handleClose}
      />
      <div
        className={`fixed inset-x-4 bottom-1/3 z-50 bg-surface-900 rounded-2xl border border-surface-700/50 shadow-2xl max-w-md mx-auto transition-all duration-200 ${isVisible ? 'opacity-100 scale-100' : 'opacity-0 scale-95'}`}
      >
        <div className="p-5">
          <div className="flex items-start justify-between mb-3">
            <span className="text-xs font-semibold text-brand-400 uppercase tracking-wider">
              Source [{citation.id}]
            </span>
            <button
              onClick={handleClose}
              className="w-7 h-7 flex items-center justify-center rounded-full hover:bg-surface-800"
            >
              <XMarkIcon className="w-4 h-4 text-surface-400" />
            </button>
          </div>

          <blockquote className="text-sm text-surface-300 leading-relaxed italic border-l-2 border-brand-500/40 pl-3 mb-4">
            &ldquo;{citation.text}&rdquo;
          </blockquote>

          {citation.source_name && (
            <p className="text-xs text-surface-500 mb-3">
              From: {citation.source_name}
            </p>
          )}

          <div className="flex gap-2">
            {citation.source_url && (
              <a
                href={citation.source_url}
                target="_blank"
                rel="noopener noreferrer"
                className="btn-primary text-sm py-2 px-4 flex items-center gap-1.5"
              >
                <ArrowTopRightOnSquareIcon className="w-4 h-4" />
                Open Source
              </a>
            )}
            <button onClick={handleClose} className="btn-secondary text-sm py-2 px-4">
              Dismiss
            </button>
          </div>
        </div>
      </div>
    </>
  );
}
