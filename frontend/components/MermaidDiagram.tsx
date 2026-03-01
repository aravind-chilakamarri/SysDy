'use client';

import { useEffect, useRef, useState, useId } from 'react';

interface Props {
  chart: string;
  caption?: string;
}

export function MermaidDiagram({ chart, caption }: Props) {
  const containerRef = useRef<HTMLDivElement>(null);
  const [svg, setSvg] = useState<string>('');
  const [error, setError] = useState<string | null>(null);
  const uniqueId = useId().replace(/:/g, '_');

  useEffect(() => {
    if (!chart || !chart.trim()) return;

    let cancelled = false;

    async function render() {
      try {
        const mermaid = (await import('mermaid')).default;

        mermaid.initialize({
          startOnLoad: false,
          theme: 'dark',
          themeVariables: {
            primaryColor: '#6366f1',
            primaryTextColor: '#e2e8f0',
            primaryBorderColor: '#818cf8',
            lineColor: '#94a3b8',
            secondaryColor: '#1e293b',
            tertiaryColor: '#0f172a',
            background: '#0f172a',
            mainBkg: '#1e293b',
            nodeBorder: '#475569',
            clusterBkg: '#1e293b',
            clusterBorder: '#334155',
            titleColor: '#e2e8f0',
            edgeLabelBackground: '#1e293b',
            nodeTextColor: '#e2e8f0',
          },
          flowchart: {
            htmlLabels: true,
            curve: 'basis',
            padding: 15,
          },
          sequence: {
            actorMargin: 50,
            mirrorActors: false,
          },
          fontFamily: 'ui-sans-serif, system-ui, -apple-system, sans-serif',
          fontSize: 14,
        });

        const id = `mermaid_${uniqueId}_${Date.now()}`;
        const { svg: renderedSvg } = await mermaid.render(id, chart.trim());
        if (!cancelled) {
          setSvg(renderedSvg);
          setError(null);
        }
      } catch (err) {
        if (!cancelled) {
          console.warn('Mermaid rendering failed:', err);
          setError('Diagram could not be rendered');
        }
      }
    }

    render();
    return () => { cancelled = true; };
  }, [chart, uniqueId]);

  if (error) {
    return (
      <div className="my-4 p-4 bg-surface-800/50 border border-surface-700 rounded-xl text-surface-400 text-xs">
        <div className="font-medium mb-1 text-surface-300">Architecture Diagram</div>
        <pre className="whitespace-pre-wrap font-mono text-xs opacity-70">{chart}</pre>
      </div>
    );
  }

  if (!svg) {
    return (
      <div className="my-4 p-6 bg-surface-800/50 border border-surface-700 rounded-xl flex items-center justify-center">
        <div className="w-5 h-5 border-2 border-brand-400 border-t-transparent rounded-full animate-spin" />
        <span className="ml-2 text-surface-400 text-sm">Rendering diagram...</span>
      </div>
    );
  }

  return (
    <div className="my-4">
      <div
        ref={containerRef}
        className="bg-surface-900/60 border border-surface-700 rounded-xl p-4 overflow-x-auto"
        dangerouslySetInnerHTML={{ __html: svg }}
      />
      {caption && (
        <p className="text-xs text-surface-500 mt-2 text-center italic">{caption}</p>
      )}
    </div>
  );
}
