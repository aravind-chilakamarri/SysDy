'use client';

import { usePathname, useRouter } from 'next/navigation';
import {
  NewspaperIcon,
  BookOpenIcon,
  RectangleStackIcon,
  Cog6ToothIcon,
} from '@heroicons/react/24/outline';
import {
  NewspaperIcon as NewspaperSolid,
  BookOpenIcon as BookOpenSolid,
  RectangleStackIcon as RectangleStackSolid,
  Cog6ToothIcon as Cog6ToothSolid,
} from '@heroicons/react/24/solid';
import clsx from 'clsx';

const tabs = [
  { href: '/today', label: 'Today', Icon: NewspaperIcon, ActiveIcon: NewspaperSolid },
  { href: '/library', label: 'Library', Icon: BookOpenIcon, ActiveIcon: BookOpenSolid },
  { href: '/flashcards', label: 'Flashcards', Icon: RectangleStackIcon, ActiveIcon: RectangleStackSolid },
  { href: '/settings', label: 'Settings', Icon: Cog6ToothIcon, ActiveIcon: Cog6ToothSolid },
];

const hiddenPaths = ['/login', '/register'];

export function BottomNav() {
  const pathname = usePathname();
  const router = useRouter();

  if (hiddenPaths.some((p) => pathname.startsWith(p))) return null;

  return (
    <nav className="fixed bottom-0 inset-x-0 z-30 bg-surface-950/80 backdrop-blur-xl border-t border-surface-800/60">
      <div
        className="flex items-center justify-around max-w-lg mx-auto"
        style={{ paddingBottom: 'env(safe-area-inset-bottom)' }}
      >
        {tabs.map(({ href, label, Icon, ActiveIcon }) => {
          const isActive =
            pathname === href ||
            (href === '/today' && pathname === '/') ||
            (href !== '/today' && pathname.startsWith(href));
          const TabIcon = isActive ? ActiveIcon : Icon;

          return (
            <button
              key={href}
              onClick={() => router.push(href)}
              className={clsx(
                'flex flex-col items-center gap-0.5 py-2 px-4 min-w-[64px] min-h-[44px] transition-colors',
                isActive ? 'text-brand-500' : 'text-surface-500',
              )}
            >
              <TabIcon className="w-6 h-6" />
              <span className="text-[10px] font-medium">{label}</span>
            </button>
          );
        })}
      </div>
    </nav>
  );
}
