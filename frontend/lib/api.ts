// ---------------------------------------------------------------------------
// API Client for System Design Daily backend
// ---------------------------------------------------------------------------

/** Backend URL: use same host as the page when on network (e.g. phone at http://192.168.1.5:3000 → http://192.168.1.5:8080). */
function getApiUrl(): string {
  if (typeof window !== 'undefined') {
    const { hostname, protocol } = window.location;
    if (hostname !== 'localhost' && hostname !== '127.0.0.1') {
      return `${protocol}//${hostname}:8080`;
    }
  }
  return process.env.NEXT_PUBLIC_API_URL || 'http://localhost:8080';
}

// ---- Types ----------------------------------------------------------------

export interface User {
  id: string;
  email: string;
}

export interface AuthResponse {
  access_token: string;
  user_id?: string;
  email?: string;
  /** When true, use the returned access_token as temp token and call auth.verifyTotp(code). */
  requires_totp?: boolean;
}

export interface TwoFactorSetupResponse {
  secret: string;
  qr_code_url: string;
}

export interface TwoFactorStatusResponse {
  enabled: boolean;
}

export interface Article {
  id: string;
  title: string;
  source_name: string;
  canonical_url: string;
  published_date: string;
  status: 'unread' | 'read';
  grounded_score?: number;
  validation_details?: ValidationDetails;
  learning_pack?: LearningPack;
}

export interface ValidationDetails {
  score: number;
  /** 0–100 per criterion */
  faithfulnessScore?: number;
  coverageScore?: number;
  clarityScore?: number;
  /** Issues found during verification (e.g. unsupported claims, missing coverage). */
  issues?: string[];
  checks: { name: string; passed: boolean; details: string }[];
}

// eslint-disable-next-line @typescript-eslint/no-explicit-any
type PackField = string | Record<string, any>;

export interface LearningPack {
  explanation: PackField;
  failure_story: PackField;
  detection: PackField;
  root_cause: PackField;
  solution: PackField;
  architecture: {
    before: PackField;
    before_diagram?: string;
    after: PackField;
    after_diagram?: string;
    [key: string]: unknown;
  };
  where_else_used: PackField;
  practical_examples: PackField;
  globalmart_example: PackField;
  flow_diagram?: string;
  citations?: Citation[];
  [key: string]: unknown;
}

export interface Citation {
  id: number;
  text: string;
  source_url?: string;
  source_name?: string;
}

export interface Term {
  id: string;
  term: string;
  definition: string;
  in_this_article: string;
  where_used: string;
  example: string;
  pitfalls: string;
  related_terms: string[];
  references: string[];
}

export interface ChatThread {
  id: string;
  article_id: string;
  created_at: string;
}

export interface ChatMessage {
  id: string;
  thread_id: string;
  role: 'user' | 'assistant';
  content: string;
  from_article?: string;
  general?: string;
  citations?: Citation[];
  created_at: string;
}

export interface QuizQuestion {
  id: string;
  type: 'mcq' | 'short_answer' | 'design_mini';
  question: string;
  options?: string[];
  correct_answer?: string;
}

export interface Quiz {
  article_id: string;
  questions: QuizQuestion[];
}

export interface QuizResult {
  score: number;
  total: number;
  results: { question_id: string; correct: boolean; explanation: string }[];
}

export interface Flashcard {
  id: string;
  front: string;
  back: string;
  due_date: string;
  interval: number;
  ease_factor: number;
}

export interface ApiError {
  detail: string;
  status: number;
}

// ---- Helpers --------------------------------------------------------------

function getToken(): string | null {
  if (typeof window === 'undefined') return null;
  return localStorage.getItem('sdd_token');
}

function authHeaders(): HeadersInit {
  const token = getToken();
  const headers: HeadersInit = { 'Content-Type': 'application/json' };
  if (token) {
    headers['Authorization'] = `Bearer ${token}`;
  }
  return headers;
}

async function request<T>(
  path: string,
  options: RequestInit = {},
): Promise<T> {
  const url = `${getApiUrl()}${path}`;
  const res = await fetch(url, {
    ...options,
    headers: {
      ...authHeaders(),
      ...(options.headers || {}),
    },
  });

  if (res.status === 401) {
    if (typeof window !== 'undefined') {
      localStorage.removeItem('sdd_token');
      window.location.href = '/login';
    }
    throw { detail: 'Unauthorized', status: 401 } as ApiError;
  }

  if (!res.ok) {
    const body = await res.json().catch(() => ({ detail: 'Unknown error' }));
    throw { detail: body.detail || res.statusText, status: res.status } as ApiError;
  }

  if (res.status === 204) return undefined as unknown as T;
  return res.json();
}

// ---- Auth -----------------------------------------------------------------

export const auth = {
  register(email: string, password: string) {
    return request<AuthResponse>('/auth/register', {
      method: 'POST',
      body: JSON.stringify({ email, password }),
    });
  },

  login(email: string, password: string, totpCode?: string) {
    return request<AuthResponse>('/auth/login', {
      method: 'POST',
      body: JSON.stringify({ email, password, totpCode: totpCode || undefined }),
    });
  },

  /** Complete login after password when requires_totp was true. Use temp token from login response. */
  verifyTotp(tempToken: string, code: string) {
    const url = `${getApiUrl()}/auth/2fa/verify`;
    return fetch(url, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        Authorization: `Bearer ${tempToken}`,
      },
      body: JSON.stringify({ code }),
    }).then(async (res) => {
      if (res.status === 401) {
        if (typeof window !== 'undefined') localStorage.removeItem('sdd_token');
        throw { detail: 'Session expired. Please sign in again.', status: 401 } as ApiError;
      }
      if (!res.ok) {
        const body = await res.json().catch(() => ({ message: 'Unknown error' }));
        throw { detail: body.detail ?? body.message ?? res.statusText, status: res.status } as ApiError;
      }
      return res.json() as Promise<AuthResponse>;
    });
  },

  getMe() {
    return request<User>('/auth/me');
  },

  get2faStatus() {
    return request<TwoFactorStatusResponse>('/auth/2fa/status');
  },

  setup2fa() {
    return request<TwoFactorSetupResponse>('/auth/2fa/setup', { method: 'POST' });
  },

  verify2faSetup(code: string) {
    return request<unknown>('/auth/2fa/verify-setup', {
      method: 'POST',
      body: JSON.stringify({ code }),
    });
  },

  disable2fa() {
    return request<unknown>('/auth/2fa/disable', { method: 'POST' });
  },
};

// ---- Articles -------------------------------------------------------------

/** Backend sends scores 0–1; we expose 0–100 and build criteria for the badge modal. */
function buildValidationDetails(vr: {
  scoreFaithfulness?: number | null;
  scoreCoverage?: number | null;
  scoreClarity?: number | null;
  issues?: string[] | null;
} | null | undefined): ValidationDetails | undefined {
  if (!vr) return undefined;
  const toPct = (s: number | null | undefined) =>
    s != null ? Math.round(s * 1000) / 10 : undefined;
  const f = toPct(vr.scoreFaithfulness);
  const c = toPct(vr.scoreCoverage);
  const cl = toPct(vr.scoreClarity);
  const avg =
    [vr.scoreFaithfulness, vr.scoreCoverage, vr.scoreClarity].filter(
      (x): x is number => x != null
    ).length === 3
      ? Math.round(
          ((vr.scoreFaithfulness! + vr.scoreCoverage! + vr.scoreClarity!) / 3) * 1000
        ) / 10
      : undefined;
  const score = avg ?? f ?? c ?? cl ?? 0;
  const issues = Array.isArray(vr.issues) ? vr.issues : [];
  const checks: { name: string; passed: boolean; details: string }[] = [
    {
      name: 'Faithfulness',
      passed: (vr.scoreFaithfulness ?? 0) >= 0.8,
      details:
        (f != null ? `${f}% — ` : '') +
        'Claims in the learning pack are supported by the source article. No unsupported or fabricated content.',
    },
    {
      name: 'Coverage',
      passed: (vr.scoreCoverage ?? 0) >= 0.7,
      details:
        (c != null ? `${c}% — ` : '') +
        'Important topics and concepts from the article are covered. Nothing major is missing.',
    },
    {
      name: 'Clarity',
      passed: (vr.scoreClarity ?? 0) >= 0.8,
      details:
        (cl != null ? `${cl}% — ` : '') +
        'The pack is clear, well-organized, and easy to follow for someone learning system design.',
    },
  ];
  return {
    score,
    faithfulnessScore: f,
    coverageScore: c,
    clarityScore: cl,
    issues: issues.length > 0 ? issues : undefined,
    checks,
  };
}

/** Backend /today returns { article, learningPack, validationReport, terms } */
interface TodayResponse {
  article?: {
    id: string;
    sourceId?: string;
    sourceName?: string;
    title: string;
    author?: string;
    publishedAt?: string;
    canonicalUrl?: string;
    status?: string;
    isRead?: boolean;
    groundedScore?: number;
  };
  learningPack?: unknown;
  validationReport?: {
    scoreFaithfulness?: number | null;
    scoreCoverage?: number | null;
    scoreClarity?: number | null;
    issues?: string[] | null;
  };
  terms?: unknown[];
}

function mapTodayToArticle(data: TodayResponse): Article {
  const a = data.article!;
  const vr = data.validationReport;
  const details = buildValidationDetails(vr);
  const score = a.groundedScore ?? details?.score;
  return {
    id: a.id,
    title: a.title,
    source_name: a.sourceName ?? 'Unknown',
    canonical_url: a.canonicalUrl ?? '',
    published_date: a.publishedAt ?? new Date().toISOString(),
    status: a.isRead ? 'read' : 'unread',
    grounded_score: score,
    validation_details: details,
    learning_pack: data.learningPack as Article['learning_pack'],
  };
}

/** Backend /articles/{id} returns { article, learningPack, validationReport } */
interface ArticleDetailResponse {
  article: {
    id: string;
    sourceId?: string;
    sourceName?: string;
    title: string;
    author?: string;
    publishedAt?: string;
    canonicalUrl?: string;
    status?: string;
    isRead?: boolean;
    groundedScore?: number;
  };
  learningPack?: unknown;
  validationReport?: {
    scoreFaithfulness?: number | null;
    scoreCoverage?: number | null;
    scoreClarity?: number | null;
    issues?: string[] | null;
  };
}

function mapArticleDetailToArticle(data: ArticleDetailResponse): Article {
  const a = data.article;
  const details = buildValidationDetails(data.validationReport);
  return {
    id: a.id,
    title: a.title,
    source_name: a.sourceName ?? 'Unknown',
    canonical_url: a.canonicalUrl ?? '',
    published_date: a.publishedAt ?? new Date().toISOString(),
    status: a.isRead ? 'read' : 'unread',
    grounded_score: a.groundedScore ?? details?.score,
    validation_details: details,
    learning_pack: data.learningPack as Article['learning_pack'],
  };
}

export const articles = {
  async getToday(): Promise<Article> {
    const url = `${getApiUrl()}/today`;
    const token = typeof window !== 'undefined' ? localStorage.getItem('sdd_token') : null;
    const res = await fetch(url, {
      headers: token ? { Authorization: `Bearer ${token}` } : {},
    });
    if (res.status === 204 || res.status === 404) {
      throw { detail: 'No article available today. Run ingestion to fetch articles.' } as ApiError;
    }
    if (res.status === 401) {
      if (typeof window !== 'undefined') localStorage.removeItem('sdd_token');
      throw { detail: 'Unauthorized', status: 401 } as ApiError;
    }
    if (!res.ok) {
      const body = await res.json().catch(() => ({}));
      throw { detail: body.detail ?? body.message ?? 'Failed to load', status: res.status } as ApiError;
    }
    const data: TodayResponse = await res.json();
    if (!data?.article) {
      throw { detail: 'No article available today.' } as ApiError;
    }
    return mapTodayToArticle(data);
  },

  async getArticles(status?: string, query?: string): Promise<Article[]> {
    const params = new URLSearchParams();
    if (status && status !== 'all') params.set('status', status);
    if (query) params.set('q', query);
    const qs = params.toString();
    const list = await request<Array<{
      id: string;
      title: string;
      sourceName?: string;
      publishedAt?: string;
      isRead?: boolean;
    }>>(`/articles${qs ? `?${qs}` : ''}`);
    return list.map((a) => ({
      id: a.id,
      title: a.title,
      source_name: a.sourceName ?? 'Unknown',
      canonical_url: '',
      published_date: a.publishedAt ?? new Date().toISOString(),
      status: (a.isRead ? 'read' : 'unread') as 'read' | 'unread',
    }));
  },

  async getArticle(id: string): Promise<Article> {
    const data = await request<ArticleDetailResponse>(`/articles/${id}`);
    return mapArticleDetailToArticle(data);
  },

  markAsRead(id: string) {
    return request<void>(`/articles/${id}/read`, { method: 'POST' });
  },
};

// ---- Terms ----------------------------------------------------------------

export const terms = {
  getArticleTerms(articleId: string) {
    return request<Term[]>(`/articles/${articleId}/terms`);
  },

  getTerm(termId: string, articleId: string) {
    return request<Term>(`/articles/${articleId}/terms/${termId}`);
  },
};

// ---- Chat -----------------------------------------------------------------

/** Backend returns camelCase; normalize to frontend snake_case. */
function mapThread(raw: { id: string; articleId?: string; createdAt?: string }): ChatThread {
  return {
    id: raw.id,
    article_id: (raw as { article_id?: string }).article_id ?? raw.articleId ?? raw.id,
    created_at: (raw as { created_at?: string }).created_at ?? raw.createdAt ?? new Date().toISOString(),
  };
}

function mapMessage(raw: Record<string, unknown>, threadId: string): ChatMessage {
  const id = String(raw.id ?? '');
  const role = (raw.role as string) ?? 'user';
  const content = (raw.content as string) ?? '';
  const createdAt = (raw.created_at as string) ?? (raw.createdAt as string) ?? new Date().toISOString();
  const citations = raw.citations as Citation[] | undefined;
  return {
    id,
    thread_id: threadId,
    role: role as 'user' | 'assistant',
    content,
    created_at: typeof createdAt === 'string' ? createdAt : new Date(createdAt as number).toISOString(),
    citations,
  };
}

export const chat = {
  async createThread(articleId: string) {
    const raw = await request<Record<string, unknown>>('/chat/threads', {
      method: 'POST',
      body: JSON.stringify({ articleId }),
    });
    return mapThread(raw);
  },

  async getThreads(articleId: string) {
    const list = await request<Record<string, unknown>[]>(`/chat/threads?articleId=${articleId}`);
    return list.map((t) => mapThread(t));
  },

  async sendMessage(threadId: string, question: string) {
    const raw = await request<Record<string, unknown>>('/chat/messages', {
      method: 'POST',
      body: JSON.stringify({ threadId, question }),
    });
    return mapMessage(raw, threadId);
  },

  async getMessages(threadId: string) {
    const list = await request<Record<string, unknown>[]>(`/chat/threads/${threadId}/messages`);
    return list.map((m) => mapMessage(m, threadId));
  },
};

// ---- Quiz -----------------------------------------------------------------

/** Backend may return questions as array or as { questions: array }; normalize to Quiz. */
function normalizeQuiz(raw: Record<string, unknown>, articleId: string): Quiz {
  const questions = Array.isArray(raw.questions)
    ? raw.questions
    : Array.isArray((raw.questions as Record<string, unknown>)?.questions)
      ? (raw.questions as { questions: unknown[] }).questions
      : [];
  return {
    article_id: (raw.article_id as string) ?? (raw.articleId as string) ?? articleId,
    questions: questions as QuizQuestion[],
  };
}

/** Backend returns { score, total, details }; normalize to QuizResult with results array. */
function normalizeQuizResult(raw: Record<string, unknown>): QuizResult {
  const score = Number(raw.score ?? 0);
  const total = Number(raw.total ?? 0);
  const details = raw.details ?? raw.results;
  const results = Array.isArray(details)
    ? (details as Record<string, unknown>[]).map((d) => ({
        question_id: String(d.question_id ?? d.questionId ?? ''),
        correct: Boolean(d.correct),
        explanation:
          (d.explanation as string) ||
          (d.expected != null && d.given != null
            ? `Expected: ${d.expected}. You answered: ${d.given}`
            : ''),
      }))
    : [];
  return { score, total, results };
}

export const quiz = {
  async getQuiz(articleId: string) {
    const raw = await request<Record<string, unknown>>(`/articles/${articleId}/quiz`);
    return normalizeQuiz(raw, articleId);
  },

  async submitQuiz(articleId: string, answers: Record<string, string>) {
    const raw = await request<Record<string, unknown>>(`/articles/${articleId}/quiz/submit`, {
      method: 'POST',
      body: JSON.stringify({ answers }),
    });
    return normalizeQuizResult(raw);
  },
};

// ---- Flashcards -----------------------------------------------------------

export const flashcards = {
  getDueFlashcards() {
    return request<Flashcard[]>('/flashcards/due');
  },

  reviewFlashcard(id: string, quality: number) {
    return request<Flashcard>(`/flashcards/${id}/review`, {
      method: 'POST',
      body: JSON.stringify({ quality }),
    });
  },
};

// ---- Ops ------------------------------------------------------------------

export interface PipelineStatus {
  status: string;
  step: number;
  totalSteps: number;
  stepLabel: string;
  done: boolean;
  failed: boolean;
}

export const ops = {
  refresh() {
    return request<{ status: string; newArticles: number }>('/ops/refresh', { method: 'POST' });
  },

  rebuild(articleId: string) {
    return request<{ status: string; articleId: string }>(`/ops/rebuild/${articleId}`, {
      method: 'POST',
    });
  },

  getStatus(articleId: string) {
    return request<PipelineStatus>(`/ops/status/${articleId}`);
  },

  processPending(limit?: number) {
    const qs = limit != null ? `?limit=${limit}` : '';
    return request<{ status: string; total: number }>(
      `/ops/process-pending${qs}`,
      { method: 'POST' },
    );
  },
};
