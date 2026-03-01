'use client';

import { useState, useEffect, useCallback } from 'react';
import { useParams } from 'next/navigation';
import { ArrowTopRightOnSquareIcon, CheckIcon } from '@heroicons/react/24/outline';
import {
  articles as articlesApi,
  terms as termsApi,
  type Article,
  type Term,
  type Citation,
} from '@/lib/api';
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

export default function ArticlePage() {
  const params = useParams();
  const articleId = params.id as string;

  const { selectedArticle, setSelectedArticle, cachePack, getCachedPack } = useAppStore();
  const [article, setArticle] = useState<Article | null>(selectedArticle);
  const [articleTerms, setArticleTerms] = useState<Term[]>([]);
  const [selectedTerm, setSelectedTerm] = useState<Term | null>(null);
  const [selectedCitation, setSelectedCitation] = useState<Citation | null>(null);
  const [activeTab, setActiveTab] = useState<Tab>('pack');
  const [loading, setLoading] = useState(!selectedArticle);
  const [error, setError] = useState<string | null>(null);
  const [markingRead, setMarkingRead] = useState(false);
  const [generateError, setGenerateError] = useState<string | null>(null);

  useEffect(() => {
    let cancelled = false;

    async function fetchData() {
      if (article && article.id === articleId && article.learning_pack) {
        // Already have the article with pack
        setLoading(false);
      } else {
        try {
          const data = await articlesApi.getArticle(articleId);
          if (cancelled) return;
          setArticle(data);
          setSelectedArticle(data);
          if (data.learning_pack) {
            cachePack(data.id, data.learning_pack);
          }
        } catch {
          // Try offline cache
          const cached = getCachedPack(articleId);
          if (cached && article) {
            setArticle({ ...article, learning_pack: cached });
          } else {
            if (!cancelled) setError('Failed to load article');
          }
        } finally {
          if (!cancelled) setLoading(false);
        }
      }

      // Fetch terms
      try {
        const t = await termsApi.getArticleTerms(articleId);
        if (!cancelled) setArticleTerms(t);
      } catch {
        // Terms might not be available
      }
    }

    fetchData();
    return () => { cancelled = true; };
  }, [articleId]);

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
      const data = await articlesApi.getArticle(articleId);
      setArticle(data);
      setSelectedArticle(data);
      if (data.learning_pack) cachePack(data.id, data.learning_pack);
      const t = await termsApi.getArticleTerms(articleId);
      setArticleTerms(t);
    } catch {
      // Will show on next reload
    }
  }, [article, articleId, setSelectedArticle, cachePack]);

  const handleTermClick = useCallback(
    async (termId: string) => {
      const term = articleTerms.find((t) => t.id === termId);
      if (term) {
        setSelectedTerm(term);
      } else {
        try {
          const t = await termsApi.getTerm(termId, articleId);
          setSelectedTerm(t);
        } catch {
          // ignore
        }
      }
    },
    [articleTerms, articleId],
  );

  if (loading) {
    return (
      <>
        <Header title="Article" showBack />
        <ArticleSkeleton />
      </>
    );
  }

  if (error || !article) {
    return (
      <>
        <Header title="Article" showBack />
        <div className="flex flex-col items-center justify-center py-20 px-6 text-center">
          <p className="text-surface-400 text-sm mb-4">{error || 'Article not found'}</p>
          <button onClick={() => window.location.reload()} className="btn-secondary text-sm py-2 px-4">
            Retry
          </button>
        </div>
      </>
    );
  }

  const date = new Date(article.published_date).toLocaleDateString('en-US', {
    weekday: 'short',
    month: 'short',
    day: 'numeric',
    year: 'numeric',
  });

  return (
    <>
      <Header title={article.source_name || 'Article'} showBack />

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
            <ChatPanel
              articleId={article.id}
              onCitationClick={(c) => setSelectedCitation(c)}
            />
          </div>
        )}

        {activeTab === 'quiz' && <QuizPanel articleId={article.id} />}
      </div>

      {/* Bottom sheets / modals */}
      <TermCard term={selectedTerm} onClose={() => setSelectedTerm(null)} />
      <CitationModal citation={selectedCitation} onClose={() => setSelectedCitation(null)} />
    </>
  );
}
