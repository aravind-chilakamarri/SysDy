'use client';

import clsx from 'clsx';
import { GroundedScoreBadge } from './GroundedScoreBadge';
import type { Article } from '@/lib/api';

interface Props {
  article: Article;
  onTap: (article: Article) => void;
}

export function ArticleCard({ article, onTap }: Props) {
  const date = new Date(article.published_date).toLocaleDateString('en-US', {
    month: 'short',
    day: 'numeric',
    year: 'numeric',
  });

  return (
    <button
      onClick={() => onTap(article)}
      className="card w-full text-left p-4 active:scale-[0.98] transition-transform"
    >
      <div className="flex items-start justify-between gap-3">
        <div className="min-w-0 flex-1">
          <h3 className="text-sm font-semibold text-slate-100 line-clamp-2 leading-snug">
            {article.title}
          </h3>
          <div className="flex items-center gap-2 mt-2">
            <span className="text-xs text-surface-400">{article.source_name}</span>
            <span className="text-surface-600">·</span>
            <span className="text-xs text-surface-500">{date}</span>
          </div>
        </div>
        <div className="flex flex-col items-end gap-2 flex-shrink-0">
          <span
            className={clsx(
              'text-2xs font-semibold px-2 py-0.5 rounded-full',
              article.status === 'read'
                ? 'bg-emerald-500/15 text-emerald-400'
                : 'bg-surface-700 text-surface-400',
            )}
          >
            {article.status === 'read' ? 'Read' : 'Unread'}
          </span>
          {article.grounded_score !== undefined && (
            <GroundedScoreBadge score={article.grounded_score} />
          )}
        </div>
      </div>
    </button>
  );
}
