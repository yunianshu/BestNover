'use client';

import Link from 'next/link';
import { usePathname } from 'next/navigation';
import { cn } from '@/lib/utils';
import {
  LayoutDashboard,
  FolderOpen,
  BookOpen,
  Users,
  Feather,
  CheckSquare,
  Sparkles,
  Settings,
} from 'lucide-react';

const navItems = [
  { href: '/', label: '指挥台', icon: LayoutDashboard },
  { href: '/projects', label: '项目', icon: FolderOpen },
  { href: '/chapters', label: '章节', icon: BookOpen },
  { href: '/characters', label: '角色', icon: Users },
  { href: '/foreshadowings', label: '伏笔', icon: Feather },
  { href: '/tasks', label: '任务', icon: CheckSquare },
  { href: '/writing-studio', label: '写作间', icon: Sparkles },
  { href: '/settings', label: '设置', icon: Settings },
];

export function Sidebar() {
  const pathname = usePathname();

  return (
    <aside className="w-56 flex-shrink-0 border-r bg-slate-950 text-slate-200 flex flex-col">
      <div className="h-14 flex items-center px-4 border-b border-slate-800">
        <span className="font-semibold text-slate-100">BestNovel</span>
      </div>
      <nav className="flex-1 overflow-auto py-4 px-3 space-y-1">
        {navItems.map((item) => {
          const Icon = item.icon;
          const active = pathname === item.href || pathname.startsWith(`${item.href}/`);
          return (
            <Link
              key={item.href}
              href={item.href}
              className={cn(
                'flex items-center gap-3 rounded-md px-3 py-2 text-sm font-medium transition-colors',
                active
                  ? 'bg-slate-900 text-white'
                  : 'text-slate-400 hover:bg-slate-900 hover:text-slate-100'
              )}
            >
              <Icon className="h-4 w-4" />
              {item.label}
            </Link>
          );
        })}
      </nav>
    </aside>
  );
}
