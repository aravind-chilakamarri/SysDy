'use client';

import { useState, useEffect, useCallback, useRef } from 'react';
import { ArrowTopRightOnSquareIcon, CheckIcon, ArrowPathIcon } from '@heroicons/react/24/outline';
import { articles as articlesApi, terms as termsApi, type Article, type Term, type Citation } from '@/lib/api';
import { useAppStore } from '@/lib/store';
import { Header } from '@/components/Header';
import { LearningPack } from '@/components/LearningPack';
import { GeneratePackProgress } from '@/components/GeneratePackProgress';
import { TermCard } from '@/components/TermCard';
import { CitationModal } from '@/components/CitationModal';
import { GroundedScoreBadge } from '@/components/GroundedScoreBadge';
import { ChatPanel } from '@/components/ChatPanel';
import { QuizPanel } from '@/components/QuizPanel';
import { ArticleSkeleton } from '@/components/LoadingSkeleton';
import clsx from 'clsx';

type Tab = 'pack' | 'chat' | 'quiz';

export default function TodayPage() {
  const [article, setArticle] = useState<Article | null>(null);
  const [articleTerms, setArticleTerms] = useState<Term[]>([]);
  const [selectedTerm, setSelectedTerm] = useState<Term | null>(null);
  const [selectedCitation, setSelectedCitation] = useState<Citation | null>(null);
  const [activeTab, setActiveTab] = useState<Tab>('pack');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [markingRead, setMarkingRead] = useState(false);
  const [refreshing, setRefreshing] = useState(false);
  const [generateError, setGenerateError] = useState<string | null>(null);

  const { setTodayArticle, cachePack, getCachedPack, loadCacheFromStorage } = useAppStore();

  // Pull-to-refresh state
  const containerRef = useRef<HTMLDivElement>(null);
  const [pullDistance, setPullDistance] = useState(0);
  const pullStartRef = useRef(0);
  const isPullingRef = useRef(false);

  const fetchArticle = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const data = await articlesApi.getToday();
      setArticle(data);
      setTodayArticle(data);

      if (data.learning_pack) {
        cachePack(data.id, data.learning_pack);
      }

      // Fetch terms
      try {
        const t = await termsApi.getArticleTerms(data.id);
        setArticleTerms(t);
      } catch {
        // Terms may not be available
      }
    } catch (err) {
      // Try offline cache
      loadCacheFromStorage();
      setError('Failed to load today\u2019s article');
    } finally {
      setLoading(false);
      setRefreshing(false);
    }
  }, [setTodayArticle, cachePack, loadCacheFromStorage]);

  useEffect(() => {
    fetchArticle();
  }, [fetchArticle]);

  // Pull-to-refresh handlers
  const handleTouchStart = useCallback((e: React.TouchEvent) => {
    if (containerRef.current && containerRef.current.scrollTop <= 0) {
      pullStartRef.current = e.touches[0].clientY;
      isPullingRef.current = true;
    }
  }, []);

  const handleTouchMove = useCallback((e: React.TouchEvent) => {
    if (!isPullingRef.current) return;
    const diff = e.touches[0].clientY - pullStartRef.current;
    if (diff > 0 && diff < 150) {
      setPullDistance(diff);
    }
  }, []);

  const handleTouchEnd = useCallback(() => {
    if (pullDistance > 80) {
      setRefreshing(true);
      fetchArticle();
    }
    setPullDistance(0);
    isPullingRef.current = false;
  }, [pullDistance, fetchArticle]);

  const handleMarkRead = async () => {
    if (!article || markingRead) return;
    setMarkingRead(true);
    try {
      await articlesApi.markAsRead(article.id);
      setArticle({ ...article, status: 'read' });
    } catch {
      // ignore
    } finally {
      setMarkingRead(false);
    }
  };

  const handlePackComplete = useCallback(async () => {
    if (!article) return;
    try {
      const data = await articlesApi.getToday();
      setArticle(data);
      setTodayArticle(data);
      if (data.learning_pack) cachePack(data.id, data.learning_pack);
      const t = await termsApi.getArticleTerms(data.id);
      setArticleTerms(t);
    } catch {
      // Will show on next reload
    }
  }, [article, setTodayArticle, cachePack]);

  const handleTermClick = useCallback(
    async (termId: string) => {
      const term = articleTerms.find((t) => t.id === termId);
      if (term) {
        setSelectedTerm(term);
      } else if (article) {
        try {
          const t = await termsApi.getTerm(termId, article.id);
          setSelectedTerm(t);
        } catch {
          // ignore
        }
      }
    },
    [articleTerms, article],
  );

  if (loading) {
    return (
      <>
        <Header title="Today" />
        <ArticleSkeleton />
      </>
    );
  }

  if (error && !article) {
    return (
      <>
        <Header title="Today" />
        <div className="flex flex-col items-center justify-center py-20 px-6 text-center">
          <div className="w-16 h-16 bg-surface-800 rounded-2xl flex items-center justify-center mb-4">
            <span className="text-3xl">&#x1F4F0;</span>
          </div>
          <h2 className="text-lg font-semibold text-slate-200 mb-2">No Article Available</h2>
          <p className="text-surface-400 text-sm mb-6 text-center max-w-sm">
            {error || 'Check back later for today\u2019s system design article.'}
          </p>
          <p className="text-surface-500 text-xs mb-4">
            New articles are pulled from RSS feeds. Check Library or try again later.
          </p>
          <button onClick={fetchArticle} className="btn-primary text-sm">
            Try Again
          </button>
        </div>
      </>
    );
  }

  if (!article) return null;

  const date = new Date(article.published_date).toLocaleDateString('en-US', {
    weekday: 'long',
    month: 'long',
    day: 'numeric',
    year: 'numeric',
  });

  return (
    <>
      <Header title="Today" />

      <div
        ref={containerRef}
        className="overflow-y-auto"
        onTouchStart={handleTouchStart}
        onTouchMove={handleTouchMove}
        onTouchEnd={handleTouchEnd}
      >
        {/* Pull-to-refresh indicator */}
        {(pullDistance > 0 || refreshing) && (
          <div className="pull-indicator" style={{ transform: `translateY(${pullDistance * 0.3}px)` }}>
            <ArrowPathIcon className={clsx('w-5 h-5', refreshing && 'animate-spin')} />
            <span className="ml-2">{refreshing ? 'Refreshing...' : 'Pull to refresh'}</span>
          </div>
        )}

        <div className="px-4 py-4 max-w-2xl mx-auto safe-pb">
          {/* Article header */}
          <div className="mb-6">
            <div className="flex items-center gap-2 mb-2">
              <span className="text-xs font-medium text-surface-500">{article.source_name}</span>
              <span className="text-surface-700">&middot;</span>
              <span className="text-xs text-surface-600">{date}</span>
            </div>

            <h1 className="text-xl font-bold text-slate-100 leading-tight mb-3 text-balance">
              {article.title}
            </h1>

            <div className="flex items-center flex-wrap gap-2">
              <GroundedScoreBadge
                score={article.grounded_score}
                details={article.validation_details}
              />

              {article.canonical_url && (
                <a
                  href={article.canonical_url}
                  target="_blank"
                  rel="noopener noreferrer"
                  className="inline-flex items-center gap-1 px-2.5 py-1 rounded-full text-xs font-medium text-surface-400 bg-surface-800 border border-surface-700/50 hover:text-surface-300 transition-colors"
                >
                  <ArrowTopRightOnSquareIcon className="w-3 h-3" />
                  Open Source
                </a>
              )}

              {article.status === 'unread' && (
                <button
                  onClick={handleMarkRead}
                  disabled={markingRead}
                  className="inline-flex items-center gap-1 px-2.5 py-1 rounded-full text-xs font-medium text-emerald-400 bg-emerald-500/10 border border-emerald-500/20 hover:bg-emerald-500/20 transition-colors disabled:opacity-50"
                >
                  <CheckIcon className="w-3 h-3" />
                  {markingRead ? 'Marking...' : 'Mark as Read'}
                </button>
              )}

              {article.status === 'read' && (
                <span className="inline-flex items-center gap-1 px-2.5 py-1 rounded-full text-xs font-medium text-emerald-400 bg-emerald-500/10">
                  <CheckIcon className="w-3 h-3" />
                  Read
                </span>
              )}
            </div>
          </div>

          {/* Tab bar */}
          <div className="flex gap-2 mb-4 border-b border-surface-800/60 pb-3">
            {(['pack', 'chat', 'quiz'] as Tab[]).map((tab) => (
              <button
                key={tab}
                onClick={() => setActiveTab(tab)}
                className={clsx('tab-pill capitalize', activeTab === tab && 'active')}
              >
                {tab === 'pack' ? 'Pack' : tab === 'chat' ? 'Chat' : 'Quiz'}
              </button>
            ))}
          </div>

          {/* Tab content */}
          {activeTab === 'pack' && article.learning_pack && (
            <LearningPack
              pack={article.learning_pack}
              terms={articleTerms}
              onTermClick={handleTermClick}
              onCitationClick={(citation) => setSelectedCitation(citation)}
            />
          )}

          {activeTab === 'pack' && !article.learning_pack && (
            <>
              <GeneratePackProgress
                articleId={article.id}
                onComplete={handlePackComplete}
                onError={(msg) => setGenerateError(msg)}
              />
              {generateError && (
                <p className="text-amber-400/90 text-xs mt-4 text-center max-w-sm mx-auto">{generateError}</p>
              )}
            </>
          )}

          {activeTab === 'chat' && (
            <div className="flex flex-col min-h-[calc(100vh-14rem)] -mx-4 px-4">
              <ChatPanel articleId={article.id} onCitationClick={(c) => setSelectedCitation(c)} />
            </div>
          )}

          {activeTab === 'quiz' && <QuizPanel articleId={article.id} />}
        </div>
      </div>

      {/* Bottom sheets / modals */}
      <TermCard term={selectedTerm} onClose={() => setSelectedTerm(null)} />
      <CitationModal citation={selectedCitation} onClose={() => setSelectedCitation(null)} />
    </>
  );
}
