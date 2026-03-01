'use client';

import { create } from 'zustand';
import { Article, LearningPack } from './api';

interface CachedPack {
  articleId: string;
  pack: LearningPack;
  cachedAt: number;
}

interface AppState {
  // Selected article (for detail views)
  selectedArticle: Article | null;
  setSelectedArticle: (article: Article | null) => void;

  // Today's article data
  todayArticle: Article | null;
  setTodayArticle: (article: Article | null) => void;

  // Offline cache for learning packs
  cachedPacks: Record<string, CachedPack>;
  cachePack: (articleId: string, pack: LearningPack) => void;
  getCachedPack: (articleId: string) => LearningPack | null;
  loadCacheFromStorage: () => void;

  // Settings
  includeKnowledgeBase: boolean;
  setIncludeKnowledgeBase: (val: boolean) => void;
}

const CACHE_KEY = 'sdd_pack_cache';
const CACHE_TTL = 7 * 24 * 60 * 60 * 1000; // 7 days

export const useAppStore = create<AppState>((set, get) => ({
  selectedArticle: null,
  setSelectedArticle: (article) => set({ selectedArticle: article }),

  todayArticle: null,
  setTodayArticle: (article) => set({ todayArticle: article }),

  cachedPacks: {},

  cachePack: (articleId, pack) => {
    const entry: CachedPack = { articleId, pack, cachedAt: Date.now() };
    const updated = { ...get().cachedPacks, [articleId]: entry };
    set({ cachedPacks: updated });
    try {
      localStorage.setItem(CACHE_KEY, JSON.stringify(updated));
    } catch {
      // Storage full — ignore
    }
  },

  getCachedPack: (articleId) => {
    const entry = get().cachedPacks[articleId];
    if (!entry) return null;
    if (Date.now() - entry.cachedAt > CACHE_TTL) return null;
    return entry.pack;
  },

  loadCacheFromStorage: () => {
    try {
      const raw = localStorage.getItem(CACHE_KEY);
      if (raw) {
        set({ cachedPacks: JSON.parse(raw) });
      }
    } catch {
      // Corrupt cache — ignore
    }
  },

  includeKnowledgeBase: false,
  setIncludeKnowledgeBase: (val) => set({ includeKnowledgeBase: val }),
}));
