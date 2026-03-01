'use client';

export function ArticleSkeleton() {
  return (
    <div className="px-4 py-6 max-w-2xl mx-auto animate-fade-in">
      <div className="skeleton h-4 w-24 mb-3" />
      <div className="skeleton h-8 w-full mb-2" />
      <div className="skeleton h-8 w-3/4 mb-4" />
      <div className="flex gap-2 mb-6">
        <div className="skeleton h-6 w-20 rounded-full" />
        <div className="skeleton h-6 w-16 rounded-full" />
      </div>
      <div className="space-y-3">
        {Array.from({ length: 6 }).map((_, i) => (
          <div key={i} className="skeleton h-14 w-full rounded-xl" />
        ))}
      </div>
    </div>
  );
}

export function LibrarySkeleton() {
  return (
    <div className="px-4 space-y-3 animate-fade-in">
      {Array.from({ length: 5 }).map((_, i) => (
        <div key={i} className="skeleton h-24 w-full rounded-xl" />
      ))}
    </div>
  );
}

export function FlashcardSkeleton() {
  return (
    <div className="flex flex-col items-center justify-center px-4 py-12 animate-fade-in">
      <div className="skeleton h-64 w-full max-w-sm rounded-2xl" />
      <div className="flex gap-3 mt-8">
        {Array.from({ length: 4 }).map((_, i) => (
          <div key={i} className="skeleton h-12 w-20 rounded-xl" />
        ))}
      </div>
    </div>
  );
}

export function ChatSkeleton() {
  return (
    <div className="px-4 py-4 space-y-4 animate-fade-in">
      <div className="skeleton h-16 w-3/4 rounded-2xl" />
      <div className="skeleton h-24 w-5/6 rounded-2xl ml-auto" />
      <div className="skeleton h-16 w-2/3 rounded-2xl" />
    </div>
  );
}

export function QuizSkeleton() {
  return (
    <div className="px-4 py-4 space-y-6 animate-fade-in">
      {Array.from({ length: 3 }).map((_, i) => (
        <div key={i} className="space-y-3">
          <div className="skeleton h-6 w-full" />
          <div className="skeleton h-6 w-4/5" />
          <div className="space-y-2 mt-2">
            {Array.from({ length: 4 }).map((_, j) => (
              <div key={j} className="skeleton h-11 w-full rounded-xl" />
            ))}
          </div>
        </div>
      ))}
    </div>
  );
}
