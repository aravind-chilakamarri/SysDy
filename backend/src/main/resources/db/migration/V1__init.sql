CREATE EXTENSION IF NOT EXISTS "vector";
CREATE EXTENSION IF NOT EXISTS "pgcrypto";

CREATE TABLE sources (
    id UUID DEFAULT gen_random_uuid() PRIMARY KEY,
    name VARCHAR(255) NOT NULL,
    type VARCHAR(50) NOT NULL DEFAULT 'RSS',
    base_url VARCHAR(1024),
    rss_url VARCHAR(1024),
    weight INT NOT NULL DEFAULT 5,
    is_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP NOT NULL DEFAULT NOW()
);

CREATE TABLE articles (
    id UUID DEFAULT gen_random_uuid() PRIMARY KEY,
    source_id UUID REFERENCES sources(id),
    title VARCHAR(1024) NOT NULL,
    author VARCHAR(512),
    published_at TIMESTAMP,
    canonical_url VARCHAR(2048) NOT NULL,
    original_url VARCHAR(2048),
    fetched_at TIMESTAMP,
    content_hash VARCHAR(64),
    status VARCHAR(50) NOT NULL DEFAULT 'NEW',
    word_count INT,
    created_at TIMESTAMP NOT NULL DEFAULT NOW(),
    UNIQUE(canonical_url)
);

CREATE TABLE article_chunks (
    id UUID DEFAULT gen_random_uuid() PRIMARY KEY,
    article_id UUID NOT NULL REFERENCES articles(id) ON DELETE CASCADE,
    chunk_index INT NOT NULL,
    text TEXT NOT NULL,
    start_offset INT NOT NULL,
    end_offset INT NOT NULL,
    embedding vector(1536),
    created_at TIMESTAMP NOT NULL DEFAULT NOW()
);
CREATE INDEX idx_article_chunks_article ON article_chunks(article_id);
CREATE INDEX idx_article_chunks_embedding ON article_chunks USING ivfflat (embedding vector_cosine_ops) WITH (lists = 100);

CREATE TABLE learning_packs (
    id UUID DEFAULT gen_random_uuid() PRIMARY KEY,
    article_id UUID NOT NULL REFERENCES articles(id) ON DELETE CASCADE,
    pack_json JSONB NOT NULL,
    model VARCHAR(100),
    generated_at TIMESTAMP NOT NULL DEFAULT NOW(),
    version INT NOT NULL DEFAULT 1,
    UNIQUE(article_id, version)
);

CREATE TABLE validation_reports (
    id UUID DEFAULT gen_random_uuid() PRIMARY KEY,
    article_id UUID NOT NULL REFERENCES articles(id) ON DELETE CASCADE,
    status VARCHAR(50) NOT NULL DEFAULT 'PENDING',
    score_faithfulness DOUBLE PRECISION,
    score_coverage DOUBLE PRECISION,
    score_clarity DOUBLE PRECISION,
    issues_json JSONB,
    generated_at TIMESTAMP NOT NULL DEFAULT NOW()
);

CREATE TABLE glossary_terms (
    id UUID DEFAULT gen_random_uuid() PRIMARY KEY,
    term VARCHAR(255) NOT NULL UNIQUE,
    aliases_json JSONB DEFAULT '[]',
    definition_short TEXT,
    definition_long TEXT,
    examples_json JSONB DEFAULT '[]',
    pitfalls_json JSONB DEFAULT '[]',
    canonical_refs_json JSONB DEFAULT '[]',
    created_at TIMESTAMP NOT NULL DEFAULT NOW()
);

CREATE TABLE term_mentions (
    id UUID DEFAULT gen_random_uuid() PRIMARY KEY,
    article_id UUID NOT NULL REFERENCES articles(id) ON DELETE CASCADE,
    term_id UUID NOT NULL REFERENCES glossary_terms(id) ON DELETE CASCADE,
    start_offset INT NOT NULL,
    end_offset INT NOT NULL
);
CREATE INDEX idx_term_mentions_article ON term_mentions(article_id);

CREATE TABLE users (
    id UUID DEFAULT gen_random_uuid() PRIMARY KEY,
    email VARCHAR(320) NOT NULL UNIQUE,
    password_hash VARCHAR(255) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT NOW()
);

CREATE TABLE user_reads (
    user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    article_id UUID NOT NULL REFERENCES articles(id) ON DELETE CASCADE,
    status VARCHAR(50) NOT NULL DEFAULT 'READ',
    read_at TIMESTAMP NOT NULL DEFAULT NOW(),
    PRIMARY KEY (user_id, article_id)
);

CREATE TABLE quizzes (
    id UUID DEFAULT gen_random_uuid() PRIMARY KEY,
    article_id UUID NOT NULL REFERENCES articles(id) ON DELETE CASCADE,
    quiz_json JSONB NOT NULL,
    generated_at TIMESTAMP NOT NULL DEFAULT NOW(),
    model VARCHAR(100)
);

CREATE TABLE quiz_attempts (
    id UUID DEFAULT gen_random_uuid() PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    quiz_id UUID NOT NULL REFERENCES quizzes(id) ON DELETE CASCADE,
    score DOUBLE PRECISION,
    answers_json JSONB NOT NULL,
    attempted_at TIMESTAMP NOT NULL DEFAULT NOW()
);

CREATE TABLE flashcards (
    id UUID DEFAULT gen_random_uuid() PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    article_id UUID NOT NULL REFERENCES articles(id) ON DELETE CASCADE,
    card_json JSONB NOT NULL,
    ease DOUBLE PRECISION NOT NULL DEFAULT 2.5,
    interval_days INT NOT NULL DEFAULT 1,
    due_at TIMESTAMP NOT NULL DEFAULT NOW(),
    created_at TIMESTAMP NOT NULL DEFAULT NOW()
);
CREATE INDEX idx_flashcards_due ON flashcards(user_id, due_at);

CREATE TABLE chat_threads (
    id UUID DEFAULT gen_random_uuid() PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    article_id UUID NOT NULL REFERENCES articles(id) ON DELETE CASCADE,
    created_at TIMESTAMP NOT NULL DEFAULT NOW()
);

CREATE TABLE chat_messages (
    id UUID DEFAULT gen_random_uuid() PRIMARY KEY,
    thread_id UUID NOT NULL REFERENCES chat_threads(id) ON DELETE CASCADE,
    role VARCHAR(20) NOT NULL,
    content TEXT NOT NULL,
    citations_json JSONB,
    created_at TIMESTAMP NOT NULL DEFAULT NOW()
);
CREATE INDEX idx_chat_messages_thread ON chat_messages(thread_id);
