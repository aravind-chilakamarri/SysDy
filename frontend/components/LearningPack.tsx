'use client';

import { useState, useCallback, useRef, useMemo } from 'react';
import clsx from 'clsx';
import { ChevronDownIcon } from '@heroicons/react/24/outline';
import type { LearningPack as LearningPackType, Term, Citation } from '@/lib/api';
import { MermaidDiagram } from './MermaidDiagram';

const LONG_PRESS_MS = 400;

interface Props {
  pack: LearningPackType;
  terms?: Term[];
  onTermClick?: (termId: string) => void;
  onCitationClick?: (citation: Citation) => void;
}

interface Section {
  key: string;
  label: string;
  icon: string;
  content: string;
  diagram?: string;
  diagramCaption?: string;
}

/* ---------- extractText: normalise nested LLM objects to flat strings ---------- */
// eslint-disable-next-line @typescript-eslint/no-explicit-any
function extractText(value: any): string {
  if (!value) return '';
  if (typeof value === 'string') return value;
  if (typeof value === 'object' && !Array.isArray(value)) {
    const skipKeys = new Set(['citations', 'chunk_id', 'sentence_range', 'before_diagram', 'after_diagram']);
    const parts: string[] = [];
    const orderedKeys = [
      'problem', 'description', 'overview', 'detailed',
      'why_it_mattered_at_scale', 'approach_taken',
      'key_design_decisions', 'trade_offs_considered',
      'implementation_details', 'before', 'after',
    ];
    const seen = new Set<string>();
    for (const k of orderedKeys) {
      if (k in value && !skipKeys.has(k)) {
        seen.add(k);
        const v = value[k];
        if (typeof v === 'string' && v.trim()) parts.push(v.trim());
        else if (typeof v === 'object') {
          const nested = extractText(v);
          if (nested) parts.push(nested);
        }
      }
    }
    for (const k of Object.keys(value)) {
      if (!seen.has(k) && !skipKeys.has(k)) {
        const v = value[k];
        if (typeof v === 'string' && v.trim()) parts.push(v.trim());
        else if (typeof v === 'object' && !Array.isArray(v)) {
          const nested = extractText(v);
          if (nested) parts.push(nested);
        }
      }
    }
    return parts.join('\n\n');
  }
  return String(value);
}

/* ---------- Build section list ---------- */
function getSections(pack: LearningPackType): Section[] {
  const sections: Section[] = [];

  const add = (
    key: string, label: string, icon: string, raw: unknown,
    opts?: { diagram?: string; diagramCaption?: string }
  ) => {
    const content = extractText(raw);
    if (content) sections.push({ key, label, icon, content, ...opts });
  };

  add('explanation', 'Explanation', '\uD83D\uDCA1', pack.explanation);
  add('failure_story', 'Failure Story', '\uD83D\uDCA5', pack.failure_story);
  add('detection', 'Detection', '\uD83D\uDD0D', pack.detection);
  add('root_cause', 'Root Cause', '\uD83C\uDF33', pack.root_cause);
  add('solution', 'Solution', '\u2705', pack.solution);

  // Architecture — with diagrams
  if (pack.architecture) {
    const arch = pack.architecture as Record<string, unknown>;
    add('architecture_before', 'Architecture (Before)', '\uD83C\uDFD7\uFE0F', arch.before, {
      diagram: typeof arch.before_diagram === 'string' ? arch.before_diagram : undefined,
      diagramCaption: 'System architecture before the change',
    });
    add('architecture_after', 'Architecture (After)', '\u2728', arch.after, {
      diagram: typeof arch.after_diagram === 'string' ? arch.after_diagram : undefined,
      diagramCaption: 'System architecture after the change',
    });
  }

  add('where_else_used', 'Where Else Used', '\uD83C\uDF10', pack.where_else_used);
  add('practical_examples', 'Practical Examples', '\uD83D\uDCDD', pack.practical_examples);
  add('globalmart_example', 'GlobalMart E-Commerce Example', '\uD83D\uDED2', pack.globalmart_example);

  // Overall flow diagram as its own section
  if (pack.flow_diagram && typeof pack.flow_diagram === 'string') {
    sections.push({
      key: 'flow_diagram',
      label: 'System Flow Diagram',
      icon: '\uD83D\uDCC8',
      content: '', // diagram-only section
      diagram: pack.flow_diagram,
      diagramCaption: 'Overall system/process flow',
    });
  }

  return sections;
}

/* ---------- TermHighlight ---------- */
function TermHighlight({
  label,
  definition,
  onOpen,
}: {
  termId: string;
  label: string;
  definition?: string;
  onOpen: () => void;
}) {
  const [showTooltip, setShowTooltip] = useState(false);
  const longPressTimer = useRef<ReturnType<typeof setTimeout> | null>(null);
  const didLongPress = useRef(false);
  const openedAtRef = useRef(0);

  const clearTimer = useCallback(() => {
    if (longPressTimer.current) {
      clearTimeout(longPressTimer.current);
      longPressTimer.current = null;
    }
  }, []);

  const handleTouchStart = useCallback(() => {
    didLongPress.current = false;
    longPressTimer.current = setTimeout(() => {
      longPressTimer.current = null;
      didLongPress.current = true;
      openedAtRef.current = Date.now();
      onOpen();
    }, LONG_PRESS_MS);
  }, [onOpen]);

  const handleTouchEnd = useCallback(() => {
    clearTimer();
    if (!didLongPress.current) {
      openedAtRef.current = Date.now();
      onOpen();
    }
  }, [clearTimer, onOpen]);

  const handleTouchMove = useCallback(() => clearTimer(), [clearTimer]);

  const handleClick = useCallback(
    (e: React.MouseEvent) => {
      e.stopPropagation();
      if (didLongPress.current) { didLongPress.current = false; return; }
      if (Date.now() - openedAtRef.current < 300) return;
      onOpen();
    },
    [onOpen],
  );

  const handleContextMenu = useCallback((e: React.MouseEvent) => { e.preventDefault(); onOpen(); }, [onOpen]);

  const tooltipText = definition
    ? (definition.length > 140 ? definition.slice(0, 137) + '...' : definition)
    : 'Click for definition';

  return (
    <span className="relative inline">
      <button
        type="button"
        className="highlighted-term"
        onClick={handleClick}
        onContextMenu={handleContextMenu}
        onMouseEnter={() => setShowTooltip(true)}
        onMouseLeave={() => setShowTooltip(false)}
        onTouchStart={handleTouchStart}
        onTouchEnd={handleTouchEnd}
        onTouchMove={handleTouchMove}
        onTouchCancel={clearTimer}
        title={definition || 'Click for definition'}
      >
        {label}
      </button>
      {showTooltip && definition && (
        <span
          className="absolute left-1/2 -translate-x-1/2 bottom-full mb-1.5 z-50 px-3 py-2 text-xs text-slate-100 bg-surface-800 border border-surface-600 rounded-lg shadow-lg max-w-xs pointer-events-none whitespace-normal"
          role="tooltip"
        >
          {tooltipText}
        </span>
      )}
    </span>
  );
}

/* ---------- Content block types ---------- */
interface TextBlock { type: 'text'; content: string }
interface CodeBlock { type: 'code'; lang: string; content: string }
interface HeadingBlock { type: 'heading'; level: number; content: string }
type ContentBlock = TextBlock | CodeBlock | HeadingBlock;

/**
 * Parse a text string into structured blocks:
 * - ### headings
 * - ```code``` blocks
 * - regular text paragraphs
 */
function parseBlocks(text: string): ContentBlock[] {
  const blocks: ContentBlock[] = [];
  const lines = text.split('\n');
  let i = 0;
  let textAccum: string[] = [];

  const flushText = () => {
    if (textAccum.length > 0) {
      const joined = textAccum.join('\n').trim();
      if (joined) blocks.push({ type: 'text', content: joined });
      textAccum = [];
    }
  };

  while (i < lines.length) {
    const line = lines[i];

    // Code block: ``` (with optional language)
    if (line.trim().startsWith('```')) {
      flushText();
      const langMatch = line.trim().match(/^```(\w*)/);
      const lang = langMatch?.[1] || '';
      const codeLines: string[] = [];
      i++;
      while (i < lines.length && !lines[i].trim().startsWith('```')) {
        codeLines.push(lines[i]);
        i++;
      }
      blocks.push({ type: 'code', lang, content: codeLines.join('\n') });
      i++; // skip closing ```
      continue;
    }

    // Heading: ### or ## or #
    const headingMatch = line.match(/^(#{1,4})\s+(.+)/);
    if (headingMatch) {
      flushText();
      blocks.push({
        type: 'heading',
        level: headingMatch[1].length,
        content: headingMatch[2].trim(),
      });
      i++;
      continue;
    }

    textAccum.push(line);
    i++;
  }
  flushText();
  return blocks;
}

/* ---------- Main Component ---------- */
export function LearningPack({ pack, terms, onTermClick, onCitationClick }: Props) {
  const [openSections, setOpenSections] = useState<Set<string>>(new Set());
  const sections = useMemo(() => getSections(pack), [pack]);

  const toggleSection = useCallback((key: string) => {
    setOpenSections((prev) => {
      const next = new Set(prev);
      if (next.has(key)) next.delete(key);
      else next.add(key);
      return next;
    });
  }, []);

  /** Render inline content — citations [n] and **highlighted terms** */
  const renderInline = useCallback(
    (text: string): React.ReactNode[] => {
      const parts: React.ReactNode[] = [];
      const regex = /(\[(\d+)\])|(\*\*([^*]+)\*\*)|(`([^`]+)`)/g;
      let lastIndex = 0;
      let match: RegExpExecArray | null;

      while ((match = regex.exec(text)) !== null) {
        if (match.index > lastIndex) {
          parts.push(text.slice(lastIndex, match.index));
        }

        if (match[1]) {
          // Citation [n]
          const citNum = parseInt(match[2], 10);
          const citation = pack.citations?.find((c) => c.id === citNum);
          parts.push(
            <button
              key={`cit-${match.index}`}
              className="citation-marker"
              onClick={() => citation && onCitationClick?.(citation)}
            >
              {match[2]}
            </button>,
          );
        } else if (match[3]) {
          // **highlighted term**
          const termText = match[4];
          const termObj = terms?.find(
            (t) => t.term.toLowerCase() === termText.toLowerCase(),
          );
          if (termObj) {
            parts.push(
              <TermHighlight
                key={`term-${match.index}`}
                termId={termObj.id}
                label={termText}
                definition={termObj.definition}
                onOpen={() => onTermClick?.(termObj.id)}
              />
            );
          } else {
            parts.push(
              <span key={`bold-${match.index}`} className="font-semibold text-slate-200">
                {termText}
              </span>,
            );
          }
        } else if (match[5]) {
          // `inline code`
          parts.push(
            <code
              key={`code-${match.index}`}
              className="px-1.5 py-0.5 bg-surface-800 text-brand-300 rounded text-xs font-mono"
            >
              {match[6]}
            </code>,
          );
        }

        lastIndex = match.index + match[0].length;
      }

      if (lastIndex < text.length) {
        parts.push(text.slice(lastIndex));
      }

      return parts;
    },
    [pack.citations, terms, onTermClick, onCitationClick],
  );

  /** Render a full text block — splits paragraphs on double newlines */
  const renderTextBlock = useCallback(
    (text: string, blockIdx: number) => {
      const paragraphs = text.split(/\n\n+/).filter(Boolean);
      return paragraphs.map((para, pIdx) => {
        // Check for list items (- or * or numbered)
        const listLines = para.split('\n').filter(Boolean);
        const isList = listLines.every(l => /^\s*[-*]\s/.test(l) || /^\s*\d+[.)]\s/.test(l));

        if (isList) {
          return (
            <ul key={`p-${blockIdx}-${pIdx}`} className="list-disc list-inside space-y-1.5 my-2 ml-2">
              {listLines.map((line, lIdx) => (
                <li key={lIdx} className="text-surface-300 leading-relaxed">
                  {renderInline(line.replace(/^\s*[-*]\s/, '').replace(/^\s*\d+[.)]\s/, ''))}
                </li>
              ))}
            </ul>
          );
        }

        return (
          <p key={`p-${blockIdx}-${pIdx}`} className="text-surface-300 leading-relaxed mb-3">
            {renderInline(para.replace(/\n/g, ' '))}
          </p>
        );
      });
    },
    [renderInline],
  );

  /** Render all content blocks for a section */
  const renderContent = useCallback(
    (section: Section) => {
      const blocks = parseBlocks(section.content);

      return (
        <div className="space-y-1">
          {blocks.map((block, idx) => {
            switch (block.type) {
              case 'heading':
                if (block.level <= 2) {
                  return (
                    <h3 key={idx} className="text-base font-bold text-slate-100 mt-5 mb-2 flex items-center gap-2">
                      <div className="w-1 h-5 bg-brand-500 rounded-full" />
                      {renderInline(block.content)}
                    </h3>
                  );
                }
                return (
                  <h4 key={idx} className="text-sm font-semibold text-slate-200 mt-4 mb-1.5">
                    {renderInline(block.content)}
                  </h4>
                );

              case 'code':
                return (
                  <div key={idx} className="my-3 rounded-lg overflow-hidden border border-surface-700">
                    {block.lang && (
                      <div className="bg-surface-800 px-3 py-1.5 text-xs text-surface-400 font-mono border-b border-surface-700">
                        {block.lang}
                      </div>
                    )}
                    <pre className="bg-surface-900/80 p-4 overflow-x-auto">
                      <code className="text-xs font-mono text-emerald-300 leading-relaxed whitespace-pre">
                        {block.content}
                      </code>
                    </pre>
                  </div>
                );

              case 'text':
                return <div key={idx}>{renderTextBlock(block.content, idx)}</div>;

              default:
                return null;
            }
          })}

          {/* Render Mermaid diagram if present */}
          {section.diagram && (
            <MermaidDiagram chart={section.diagram} caption={section.diagramCaption} />
          )}
        </div>
      );
    },
    [renderInline, renderTextBlock],
  );

  return (
    <div className="rounded-lg border border-surface-800/60 overflow-hidden">
      {sections.map((section) => {
        const isOpen = openSections.has(section.key);
        return (
          <div key={section.key} className="pack-section overflow-hidden">
            <button
              onClick={() => toggleSection(section.key)}
              className="pack-section-trigger flex items-center justify-between w-full px-4 py-3 text-left text-sm"
            >
              <div className="flex items-center gap-3 min-w-0">
                <span className="text-sm flex-shrink-0 opacity-70" aria-hidden>
                  {section.icon}
                </span>
                <span className="truncate">{section.label}</span>
              </div>
              <ChevronDownIcon
                className={clsx(
                  'pack-section-chevron w-4 h-4 flex-shrink-0',
                  isOpen && 'rotate-180',
                )}
              />
            </button>
            <div className={clsx('accordion-content', isOpen && 'open')}>
              <div>
                <div className="px-4 pb-4 pt-0 text-sm border-t border-surface-800/60">
                  {renderContent(section)}
                </div>
              </div>
            </div>
          </div>
        );
      })}
    </div>
  );
}
