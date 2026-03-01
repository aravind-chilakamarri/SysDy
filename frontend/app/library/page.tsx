'use client';

import { useState, useEffect, useCallback, useRef } from 'react';
import { useRouter } from 'next/navigation';
import { MagnifyingGlassIcon, XMarkIcon } from '@heroicons/react/24/outline';
import { articles as articlesApi, type Article } from '@/lib/api';
import { useAppStore } from '@/lib/store';
import { Header } from '@/components/Header';
import { ArticleCard } from '@/components/ArticleCard';
import { LibrarySkeleton } from '@/components/LoadingSkeleton';
import clsx from 'clsx';

type Filter = 'unread' | 'read' | 'all';

export default function LibraryPage() {
  const [articleList, setArticleList] = useState<Article[]>([]);
  const [filter, setFilter] = useState<Filter>('unread');
  const [search, setSearch] = useState('');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const router = useRouter();
  const { setSelectedArticle } = useAppStore();
  const debounceRef = useRef<NodeJS.Timeout | null>(null);

  const fetchArticles = useCallback(async (status: Filter, query: string) => {
    setLoading(true);
    setError(null);
    try {
      const data = await articlesApi.getArticles(status, query || undefined);
      setArticleList(data);
    } catch {
      setError('Failed to load articles');
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    fetchArticles(filter, search);
  }, [filter, fetchArticles]);

  // Debounced search
  useEffect(() => {
    if (debounceRef.current) clearTimeout(debounceRef.current);
    debounceRef.current = setTimeout(() => {
      fetchArticles(filter, search);
    }, 300);
    return () => {
      if (debounceRef.current) clearTimeout(debounceRef.current);
    };
  }, [search, filter, fetchArticles]);

  const handleArticleTap = (article: Article) => {
    setSelectedArticle(article);
    router.push(`/article/${article.id}`);
  };

  return (
    <>
      <Header title="Library" />

      <div className="px-4 py-4 max-w-2xl mx-auto safe-pb">
        {/* Search */}
        <div className="relative mb-4">
          <MagnifyingGlassIcon className="absolute left-3 top-1/2 -translate-y-1/2 w-4 h-4 text-surface-500" />
          <input
            type="text"
            value={search}
            onChange={(e) => setSearch(e.target.value)}
            placeholder="Search articles..."
            className="input-base pl-9 pr-9 py-2.5 text-sm"
          />
          {search && (
            <button
              onClick={() => setSearch('')}
              className="absolute right-3 top-1/2 -translate-y-1/2"
            >
              <XMarkIcon className="w-4 h-4 text-surface-500" />
            </button>
          )}
        </div>

        {/* Filter tabs */}
        <div className="flex gap-2 mb-4">
          {(['unread', 'read', 'all'] as Filter[]).map((f) => (
            <button
              key={f}
              onClick={() => setFilter(f)}
              className={clsx('tab-pill capitalize', filter === f && 'active')}
            >
              {f}
            </button>
          ))}
        </div>

        {/* Articles */}
        {loading && <LibrarySkeleton />}

        {!loading && error && (
          <div className="text-center py-12">
            <p className="text-surface-400 text-sm mb-3">{error}</p>
            <button onClick={() => fetchArticles(filter, search)} className="btn-secondary text-sm py-2 px-4">
              Retry
            </button>
          </div>
        )}

        {!loading && !error && articleList.length === 0 && (
          <div className="text-center py-16">
            <div className="w-16 h-16 bg-surface-800 rounded-2xl flex items-center justify-center mx-auto mb-4">
              <span className="text-3xl">&#x1F4DA;</span>
            </div>
            <h3 className="text-base font-semibold text-slate-200 mb-1">No articles found</h3>
            <p className="text-surface-400 text-sm">
              {search
                ? `No results for "${search}"`
                : filter === 'unread'
                  ? 'All caught up! No unread articles.'
                  : 'No articles available yet.'}
            </p>
          </div>
        )}

        {!loading && !error && articleList.length > 0 && (
          <div className="space-y-3">
            {articleList.map((article) => (
              <ArticleCard key={article.id} article={article} onTap={handleArticleTap} />
            ))}
          </div>
        )}
      </div>
    </>
  );
}
