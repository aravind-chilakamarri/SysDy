'use client';

import { useState, useEffect, useCallback } from 'react';
import { flashcards as flashcardsApi, type Flashcard } from '@/lib/api';
import { Header } from '@/components/Header';
import { FlashcardViewer } from '@/components/FlashcardViewer';
import { FlashcardSkeleton } from '@/components/LoadingSkeleton';
import { CheckIcon, ArrowPathIcon } from '@heroicons/react/24/outline';

export default function FlashcardsPage() {
  const [cards, setCards] = useState<Flashcard[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [completed, setCompleted] = useState(false);

  const fetchCards = useCallback(async () => {
    setLoading(true);
    setError(null);
    setCompleted(false);
    try {
      const data = await flashcardsApi.getDueFlashcards();
      setCards(data);
      if (data.length === 0) setCompleted(true);
    } catch {
      setError('Failed to load flashcards');
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    fetchCards();
  }, [fetchCards]);

  const handleComplete = () => {
    setCompleted(true);
  };

  return (
    <>
      <Header title="Flashcards" />

      <div className="max-w-2xl mx-auto safe-pb">
        {loading && <FlashcardSkeleton />}

        {!loading && error && (
          <div className="flex flex-col items-center justify-center py-20 px-4 text-center">
            <p className="text-surface-400 text-sm mb-3">{error}</p>
            <button onClick={fetchCards} className="btn-secondary text-sm py-2 px-4">
              Retry
            </button>
          </div>
        )}

        {!loading && !error && completed && (
          <div className="flex flex-col items-center justify-center py-20 px-6 text-center">
            <div className="w-20 h-20 bg-emerald-500/10 rounded-full flex items-center justify-center mb-6">
              <CheckIcon className="w-10 h-10 text-emerald-400" />
            </div>
            <h2 className="text-xl font-bold text-slate-100 mb-2">All caught up!</h2>
            <p className="text-surface-400 text-sm mb-6">
              You&apos;ve reviewed all your due flashcards. Great work!
            </p>
            <button onClick={fetchCards} className="btn-secondary text-sm py-2 px-4 flex items-center gap-2">
              <ArrowPathIcon className="w-4 h-4" />
              Check Again
            </button>
          </div>
        )}

        {!loading && !error && !completed && cards.length > 0 && (
          <FlashcardViewer cards={cards} onComplete={handleComplete} />
        )}
      </div>
    </>
  );
}
