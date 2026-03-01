'use client';

import { useState, useRef, useEffect, useCallback } from 'react';
import { PaperAirplaneIcon } from '@heroicons/react/24/solid';
import { chat as chatApi, type ChatMessage, type ChatThread, type Citation } from '@/lib/api';
import { ChatSkeleton } from './LoadingSkeleton';
import clsx from 'clsx';

interface Props {
  articleId: string;
  onCitationClick?: (citation: Citation) => void;
}

export function ChatPanel({ articleId, onCitationClick }: Props) {
  const [thread, setThread] = useState<ChatThread | null>(null);
  const [messages, setMessages] = useState<ChatMessage[]>([]);
  const [input, setInput] = useState('');
  const [sending, setSending] = useState(false);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const scrollRef = useRef<HTMLDivElement>(null);
  const inputRef = useRef<HTMLInputElement>(null);

  // Initialize thread
  useEffect(() => {
    let cancelled = false;

    async function init() {
      try {
        const threads = await chatApi.getThreads(articleId);
        let activeThread: ChatThread;

        if (threads.length > 0) {
          activeThread = threads[0];
        } else {
          activeThread = await chatApi.createThread(articleId);
        }

        if (cancelled) return;
        setThread(activeThread);

        const msgs = await chatApi.getMessages(activeThread.id);
        if (cancelled) return;
        setMessages(msgs);
      } catch (err) {
        if (!cancelled) setError('Failed to load chat');
      } finally {
        if (!cancelled) setLoading(false);
      }
    }

    init();
    return () => { cancelled = true; };
  }, [articleId]);

  // Auto-scroll on new messages
  useEffect(() => {
    scrollRef.current?.scrollTo({ top: scrollRef.current.scrollHeight, behavior: 'smooth' });
  }, [messages]);

  const sendMessage = useCallback(async () => {
    if (!input.trim() || !thread || sending) return;

    const question = input.trim();
    setInput('');
    setSending(true);
    setError(null);

    // Optimistic user message
    const tempMsg: ChatMessage = {
      id: `temp-${Date.now()}`,
      thread_id: thread.id,
      role: 'user',
      content: question,
      created_at: new Date().toISOString(),
    };
    setMessages((prev) => [...prev, tempMsg]);

    try {
      const response = await chatApi.sendMessage(thread.id, question);
      setMessages((prev) => {
        // Replace temp message with real user message, add assistant response
        const withoutTemp = prev.filter((m) => m.id !== tempMsg.id);
        return [
          ...withoutTemp,
          { ...tempMsg, id: `user-${Date.now()}` },
          response,
        ];
      });
    } catch {
      setError('Failed to send message');
      setMessages((prev) => prev.filter((m) => m.id !== tempMsg.id));
    } finally {
      setSending(false);
      inputRef.current?.focus();
    }
  }, [input, thread, sending]);

  const handleKeyDown = (e: React.KeyboardEvent) => {
    if (e.key === 'Enter' && !e.shiftKey) {
      e.preventDefault();
      sendMessage();
    }
  };

  const renderMessageContent = (msg: ChatMessage) => {
    const parts: React.ReactNode[] = [];
    const text = msg.content;
    const regex = /\[(\d+)\]/g;
    let lastIndex = 0;
    let match: RegExpExecArray | null;

    while ((match = regex.exec(text)) !== null) {
      if (match.index > lastIndex) {
        parts.push(text.slice(lastIndex, match.index));
      }
      const citNum = parseInt(match[1], 10);
      const citation = msg.citations?.find((c) => c.id === citNum);
      parts.push(
        <button
          key={`cit-${match.index}`}
          className="citation-marker"
          onClick={() => citation && onCitationClick?.(citation)}
        >
          {match[1]}
        </button>,
      );
      lastIndex = match.index + match[0].length;
    }
    if (lastIndex < text.length) parts.push(text.slice(lastIndex));
    return parts;
  };

  if (loading) return <ChatSkeleton />;

  return (
    <div className="flex flex-col min-h-0 flex-1">
      {/* Messages - scrollable, takes remaining space */}
      <div ref={scrollRef} className="flex-1 min-h-0 overflow-y-auto overflow-x-hidden px-4 py-4 space-y-3">
        {messages.length === 0 && (
          <div className="flex flex-col items-center justify-center h-full text-center py-12">
            <p className="text-surface-400 text-sm mb-1">Ask anything about this article</p>
            <p className="text-surface-600 text-xs">
              Your questions will be answered with context from the article
            </p>
          </div>
        )}

        {messages.map((msg) => (
          <div key={msg.id}>
            {/* Section headers for assistant messages */}
            {msg.role === 'assistant' && msg.from_article && (
              <p className="text-2xs font-semibold text-brand-400 uppercase tracking-wider mb-1 px-1">
                From the article
              </p>
            )}
            <div
              className={clsx(
                'max-w-[85%] px-4 py-3',
                msg.role === 'user' ? 'message-user ml-auto' : 'message-assistant mr-auto',
              )}
            >
              <p className="text-sm leading-relaxed whitespace-pre-wrap">
                {renderMessageContent(msg)}
              </p>
            </div>
            {msg.role === 'assistant' && msg.general && (
              <div className="mt-2 mr-auto max-w-[85%]">
                <p className="text-2xs font-semibold text-surface-500 uppercase tracking-wider mb-1 px-1">
                  General background
                </p>
                <div className="message-assistant px-4 py-3">
                  <p className="text-sm text-surface-400 leading-relaxed">{msg.general}</p>
                </div>
              </div>
            )}
          </div>
        ))}

        {sending && (
          <div className="message-assistant mr-auto max-w-[85%] px-4 py-3">
            <div className="flex gap-1.5">
              <div className="w-2 h-2 bg-surface-500 rounded-full animate-bounce" style={{ animationDelay: '0ms' }} />
              <div className="w-2 h-2 bg-surface-500 rounded-full animate-bounce" style={{ animationDelay: '150ms' }} />
              <div className="w-2 h-2 bg-surface-500 rounded-full animate-bounce" style={{ animationDelay: '300ms' }} />
            </div>
          </div>
        )}
      </div>

      {/* Error */}
      {error && (
        <div className="px-4 py-2">
          <p className="text-xs text-red-400 text-center">{error}</p>
        </div>
      )}

      {/* Input - sticky at bottom, always visible */}
      <div className="flex-shrink-0 border-t border-surface-800/60 bg-surface-950/95 backdrop-blur-sm px-4 py-3 pb-[calc(0.75rem+env(safe-area-inset-bottom))]">
        <div className="flex items-center gap-2 max-w-2xl mx-auto">
          <input
            ref={inputRef}
            type="text"
            value={input}
            onChange={(e) => setInput(e.target.value)}
            onKeyDown={handleKeyDown}
            placeholder="Ask about this article..."
            className="input-base py-2.5 text-sm"
            disabled={sending}
          />
          <button
            onClick={sendMessage}
            disabled={!input.trim() || sending}
            className="flex items-center justify-center w-10 h-10 bg-brand-600 hover:bg-brand-500 rounded-xl transition-colors disabled:opacity-40 flex-shrink-0"
          >
            <PaperAirplaneIcon className="w-4 h-4 text-white" />
          </button>
        </div>
      </div>
    </div>
  );
}
