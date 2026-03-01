'use client';

import { useState, useCallback } from 'react';
import clsx from 'clsx';
import { ArrowPathIcon, CheckIcon } from '@heroicons/react/24/outline';
import { flashcards as flashcardsApi, type Flashcard } from '@/lib/api';

interface Props {
  cards: Flashcard[];
  onComplete: () => void;
}

const QUALITY_BUTTONS = [
  { quality: 1, label: 'Again', color: 'bg-red-500/20 border-red-500/30 text-red-400 hover:bg-red-500/30' },
  { quality: 2, label: 'Hard', color: 'bg-amber-500/20 border-amber-500/30 text-amber-400 hover:bg-amber-500/30' },
  { quality: 3, label: 'Good', color: 'bg-emerald-500/20 border-emerald-500/30 text-emerald-400 hover:bg-emerald-500/30' },
  { quality: 5, label: 'Easy', color: 'bg-brand-500/20 border-brand-500/30 text-brand-400 hover:bg-brand-500/30' },
];

export function FlashcardViewer({ cards, onComplete }: Props) {
  const [currentIndex, setCurrentIndex] = useState(0);
  const [isFlipped, setIsFlipped] = useState(false);
  const [reviewing, setReviewing] = useState(false);
  const [reviewedCount, setReviewedCount] = useState(0);

  const currentCard = cards[currentIndex];

  const handleFlip = () => setIsFlipped((prev) => !prev);

  const handleRate = useCallback(
    async (quality: number) => {
      if (!currentCard || reviewing) return;
      setReviewing(true);

      try {
        await flashcardsApi.reviewFlashcard(currentCard.id, quality);
        setReviewedCount((prev) => prev + 1);

        if (currentIndex < cards.length - 1) {
          setCurrentIndex((prev) => prev + 1);
          setIsFlipped(false);
        } else {
          onComplete();
        }
      } catch {
        // Silently fail — offline-friendly
      } finally {
        setReviewing(false);
      }
    },
    [currentCard, currentIndex, cards.length, reviewing, onComplete],
  );

  if (!currentCard) {
    return (
      <div className="flex flex-col items-center justify-center py-20 px-4 text-center">
        <CheckIcon className="w-16 h-16 text-emerald-400 mb-4" />
        <h2 className="text-xl font-bold text-slate-100 mb-2">All caught up!</h2>
        <p className="text-surface-400 text-sm">
          You&apos;ve reviewed all due flashcards. Come back later for more.
        </p>
      </div>
    );
  }

  return (
    <div className="flex flex-col items-center px-4 py-8">
      {/* Progress */}
      <div className="w-full max-w-sm mb-6">
        <div className="flex items-center justify-between text-xs text-surface-500 mb-2">
          <span>{reviewedCount} reviewed</span>
          <span>{cards.length - currentIndex} remaining</span>
        </div>
        <div className="h-1.5 bg-surface-800 rounded-full overflow-hidden">
          <div
            className="h-full bg-brand-500 rounded-full transition-all duration-300"
            style={{ width: `${(reviewedCount / cards.length) * 100}%` }}
          />
        </div>
      </div>

      {/* Card */}
      <button
        onClick={handleFlip}
        className="flashcard-container w-full max-w-sm cursor-pointer"
        aria-label={isFlipped ? 'Show question' : 'Show answer'}
      >
        <div className={clsx('flashcard-inner w-full', isFlipped && 'flipped')}>
          {/* Front */}
          <div className="flashcard-face w-full min-h-[280px] card p-6 flex flex-col items-center justify-center text-center">
            <p className="text-2xs font-semibold text-brand-400 uppercase tracking-wider mb-3">
              Question
            </p>
            <p className="text-lg font-medium text-slate-100 leading-relaxed">
              {currentCard.front}
            </p>
            <p className="text-xs text-surface-600 mt-4 flex items-center gap-1">
              <ArrowPathIcon className="w-3 h-3" /> Tap to flip
            </p>
          </div>

          {/* Back */}
          <div className="flashcard-face flashcard-back absolute inset-0 w-full min-h-[280px] card p-6 flex flex-col items-center justify-center text-center bg-surface-800">
            <p className="text-2xs font-semibold text-emerald-400 uppercase tracking-wider mb-3">
              Answer
            </p>
            <p className="text-base text-surface-200 leading-relaxed whitespace-pre-wrap">
              {currentCard.back}
            </p>
          </div>
        </div>
      </button>

      {/* Rating buttons — shown when flipped */}
      <div
        className={clsx(
          'flex gap-3 mt-8 w-full max-w-sm transition-all duration-300',
          isFlipped ? 'opacity-100 translate-y-0' : 'opacity-0 translate-y-4 pointer-events-none',
        )}
      >
        {QUALITY_BUTTONS.map(({ quality, label, color }) => (
          <button
            key={quality}
            onClick={() => handleRate(quality)}
            disabled={reviewing}
            className={clsx(
              'flex-1 py-3 rounded-xl text-sm font-semibold border transition-all active:scale-95 disabled:opacity-50',
              color,
            )}
          >
            {label}
          </button>
        ))}
      </div>
    </div>
  );
}
