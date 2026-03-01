'use client';

import { useState, useEffect } from 'react';
import clsx from 'clsx';
import { CheckCircleIcon, XCircleIcon } from '@heroicons/react/24/solid';
import { quiz as quizApi, type Quiz, type QuizResult } from '@/lib/api';
import { QuizSkeleton } from './LoadingSkeleton';

interface Props {
  articleId: string;
}

export function QuizPanel({ articleId }: Props) {
  const [quizData, setQuizData] = useState<Quiz | null>(null);
  const [answers, setAnswers] = useState<Record<string, string>>({});
  const [result, setResult] = useState<QuizResult | null>(null);
  const [loading, setLoading] = useState(true);
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    let cancelled = false;
    async function fetchQuiz() {
      try {
        const data = await quizApi.getQuiz(articleId);
        if (!cancelled) setQuizData(data);
      } catch {
        if (!cancelled) setError('Failed to load quiz');
      } finally {
        if (!cancelled) setLoading(false);
      }
    }
    fetchQuiz();
    return () => { cancelled = true; };
  }, [articleId]);

  const handleSubmit = async () => {
    if (!quizData || submitting) return;
    setSubmitting(true);
    setError(null);

    try {
      const res = await quizApi.submitQuiz(articleId, answers);
      setResult(res);
    } catch {
      setError('Failed to submit quiz');
    } finally {
      setSubmitting(false);
    }
  };

  const handleRetry = () => {
    setResult(null);
    setAnswers({});
  };

  if (loading) return <QuizSkeleton />;

  if (error && !quizData) {
    return (
      <div className="flex flex-col items-center justify-center py-16 px-4">
        <p className="text-surface-400 text-sm mb-3">{error}</p>
        <button onClick={() => window.location.reload()} className="btn-secondary text-sm py-2 px-4">
          Retry
        </button>
      </div>
    );
  }

  const questions = Array.isArray(quizData?.questions) ? quizData.questions : [];
  if (!quizData || questions.length === 0) {
    return (
      <div className="flex flex-col items-center justify-center py-16 px-4">
        <p className="text-surface-400 text-sm">No quiz available for this article yet.</p>
      </div>
    );
  }

  // Show results
  if (result) {
    return (
      <div className="px-4 py-6 space-y-6">
        {/* Score banner */}
        <div className="text-center py-6">
          <p className="text-5xl font-bold text-brand-400 mb-2">
            {result.score}/{result.total}
          </p>
          <p className="text-surface-400 text-sm">
            {result.score === result.total
              ? 'Perfect score!'
              : result.score >= result.total * 0.7
                ? 'Great job!'
                : 'Keep learning!'}
          </p>
        </div>

        {/* Question results */}
        <div className="space-y-4">
          {questions.map((q, i) => {
            const resultsList = result?.results ?? [];
            const qResult = resultsList.find((r) => r.question_id === q.id);
            return (
              <div key={q.id} className="card p-4">
                <div className="flex items-start gap-2 mb-2">
                  {qResult?.correct ? (
                    <CheckCircleIcon className="w-5 h-5 text-emerald-400 flex-shrink-0 mt-0.5" />
                  ) : (
                    <XCircleIcon className="w-5 h-5 text-red-400 flex-shrink-0 mt-0.5" />
                  )}
                  <p className="text-sm font-medium text-slate-200">
                    {i + 1}. {q.question}
                  </p>
                </div>
                {qResult?.explanation && (
                  <p className="text-xs text-surface-400 ml-7">{qResult.explanation}</p>
                )}
              </div>
            );
          })}
        </div>

        <button onClick={handleRetry} className="btn-secondary w-full text-sm">
          Try Again
        </button>
      </div>
    );
  }

  // Show quiz questions
  return (
    <div className="px-4 py-6 space-y-6">
      {questions.map((q, i) => (
        <div key={q.id} className="space-y-3">
          <p className="text-sm font-semibold text-slate-200">
            <span className="text-brand-400 mr-1">{i + 1}.</span> {q.question}
          </p>

          {q.type === 'mcq' && q.options && (
            <div className="space-y-2">
              {q.options.map((option, optIdx) => (
                <button
                  key={optIdx}
                  onClick={() => setAnswers((prev) => ({ ...prev, [q.id]: option }))}
                  className={clsx(
                    'w-full text-left px-4 py-3 rounded-xl border text-sm transition-all',
                    answers[q.id] === option
                      ? 'bg-brand-600/20 border-brand-500/40 text-slate-100'
                      : 'bg-surface-800/50 border-surface-700/30 text-surface-300 hover:border-surface-600',
                  )}
                >
                  <span className="text-surface-500 mr-2 font-medium">
                    {String.fromCharCode(65 + optIdx)}.
                  </span>
                  {option}
                </button>
              ))}
            </div>
          )}

          {q.type === 'short_answer' && (
            <input
              type="text"
              value={answers[q.id] || ''}
              onChange={(e) => setAnswers((prev) => ({ ...prev, [q.id]: e.target.value }))}
              placeholder="Type your answer..."
              className="input-base text-sm"
            />
          )}

          {q.type === 'design_mini' && (
            <textarea
              value={answers[q.id] || ''}
              onChange={(e) => setAnswers((prev) => ({ ...prev, [q.id]: e.target.value }))}
              placeholder="Describe your design approach..."
              className="input-base text-sm min-h-[120px] resize-y"
              rows={4}
            />
          )}
        </div>
      ))}

      {error && <p className="text-xs text-red-400 text-center">{error}</p>}

      <button
        onClick={handleSubmit}
        disabled={submitting || Object.keys(answers).length === 0}
        className="btn-primary w-full"
      >
        {submitting ? 'Submitting...' : 'Submit Answers'}
      </button>
    </div>
  );
}
