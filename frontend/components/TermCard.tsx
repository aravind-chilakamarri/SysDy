'use client';

import { useEffect, useRef, useState, useCallback } from 'react';
import { XMarkIcon } from '@heroicons/react/24/outline';
import type { Term } from '@/lib/api';

interface Props {
  term: Term | null;
  onClose: () => void;
}

export function TermCard({ term, onClose }: Props) {
  const [isVisible, setIsVisible] = useState(false);
  const [dragY, setDragY] = useState(0);
  const startYRef = useRef(0);
  const isDraggingRef = useRef(false);
  const sheetRef = useRef<HTMLDivElement>(null);

  useEffect(() => {
    if (term) {
      requestAnimationFrame(() => setIsVisible(true));
    } else {
      setIsVisible(false);
    }
  }, [term]);

  const handleClose = useCallback(() => {
    setIsVisible(false);
    setTimeout(onClose, 300);
  }, [onClose]);

  const handleTouchStart = useCallback((e: React.TouchEvent) => {
    startYRef.current = e.touches[0].clientY;
    isDraggingRef.current = true;
  }, []);

  const handleTouchMove = useCallback((e: React.TouchEvent) => {
    if (!isDraggingRef.current) return;
    const diff = e.touches[0].clientY - startYRef.current;
    if (diff > 0) {
      setDragY(diff);
    }
  }, []);

  const handleTouchEnd = useCallback(() => {
    isDraggingRef.current = false;
    if (dragY > 100) {
      handleClose();
    }
    setDragY(0);
  }, [dragY, handleClose]);

  if (!term) return null;

  return (
    <>
      <div
        className={`bottom-sheet-backdrop transition-opacity duration-300 ${isVisible ? 'opacity-100' : 'opacity-0'}`}
        onClick={handleClose}
      />
      <div
        ref={sheetRef}
        className={`bottom-sheet transition-transform duration-300 ${isVisible ? 'translate-y-0' : 'translate-y-full'}`}
        style={{ transform: isVisible ? `translateY(${dragY}px)` : 'translateY(100%)' }}
        onTouchStart={handleTouchStart}
        onTouchMove={handleTouchMove}
        onTouchEnd={handleTouchEnd}
      >
        <div className="bottom-sheet-handle" />
        <div className="px-5 pb-8 pt-2 overflow-y-auto max-h-[80vh]">
          {/* Header */}
          <div className="flex items-start justify-between mb-4">
            <h3 className="text-xl font-bold text-slate-100 pr-4">{term.term}</h3>
            <button
              onClick={handleClose}
              className="w-8 h-8 flex items-center justify-center rounded-full hover:bg-surface-800 flex-shrink-0"
            >
              <XMarkIcon className="w-5 h-5 text-surface-400" />
            </button>
          </div>

          {/* Definition */}
          <div className="mb-4">
            <p className="text-sm text-surface-300 leading-relaxed">{term.definition}</p>
          </div>

          {/* In this article */}
          {term.in_this_article && (
            <div className="mb-4">
              <h4 className="text-xs font-semibold text-brand-400 uppercase tracking-wider mb-1.5">
                In This Article
              </h4>
              <p className="text-sm text-surface-300 leading-relaxed">{term.in_this_article}</p>
            </div>
          )}

          {/* Where Used */}
          {term.where_used && (
            <div className="mb-4">
              <h4 className="text-xs font-semibold text-brand-400 uppercase tracking-wider mb-1.5">
                Where Used
              </h4>
              <p className="text-sm text-surface-300 leading-relaxed">{term.where_used}</p>
            </div>
          )}

          {/* Example */}
          {term.example && (
            <div className="mb-4">
              <h4 className="text-xs font-semibold text-brand-400 uppercase tracking-wider mb-1.5">
                Example
              </h4>
              <div className="bg-surface-800/50 rounded-xl p-3 border border-surface-700/30">
                <p className="text-sm text-surface-300 leading-relaxed font-mono">{term.example}</p>
              </div>
            </div>
          )}

          {/* Pitfalls */}
          {term.pitfalls && (
            <div className="mb-4">
              <h4 className="text-xs font-semibold text-amber-400 uppercase tracking-wider mb-1.5">
                Pitfalls
              </h4>
              <p className="text-sm text-surface-300 leading-relaxed">{term.pitfalls}</p>
            </div>
          )}

          {/* Related Terms */}
          {term.related_terms && term.related_terms.length > 0 && (
            <div className="mb-4">
              <h4 className="text-xs font-semibold text-brand-400 uppercase tracking-wider mb-1.5">
                Related Terms
              </h4>
              <div className="flex flex-wrap gap-2">
                {term.related_terms.map((rt) => (
                  <span
                    key={rt}
                    className="px-2.5 py-1 bg-surface-800 rounded-full text-xs text-surface-300 border border-surface-700/50"
                  >
                    {rt}
                  </span>
                ))}
              </div>
            </div>
          )}

          {/* References */}
          {term.references && term.references.length > 0 && (
            <div>
              <h4 className="text-xs font-semibold text-brand-400 uppercase tracking-wider mb-1.5">
                References
              </h4>
              <ul className="space-y-1">
                {term.references.map((ref, i) => (
                  <li key={i} className="text-xs text-surface-400 truncate">{ref}</li>
                ))}
              </ul>
            </div>
          )}
        </div>
      </div>
    </>
  );
}
