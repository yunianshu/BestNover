'use client';

import Link from 'next/link';
import { usePathname } from 'next/navigation';
import {
  LayoutDashboard,
  BookOpen,
  FileText,
  Users,
  Eye,
  ListTodo,
  Pencil,
  Search,
  Settings,
  Bot,
} from 'lucide-react';
import { cn } from '@/lib/utils';

const navItems = [
  { href: '/', label: 'AI 指挥台', icon: LayoutDashboard },
  { href: '/writing-studio', label: 'AI 写作室', icon: Pencil },
  { href: '/automation', label: '自动创作', icon: Bot },
  { href: '/projects', label: '项目', icon: BookOpen },
  { href: '/chapters', label: '章节', icon: FileText },
  { href: '/characters', label: '角色', icon: Users },
  { href: '/foreshadowings', label: '伏笔', icon: Eye },
  { href: '/tasks', label: '任务', icon: ListTodo },
  { href: '/quality-review', label: '质量审稿', icon: FileText },
  { href: '/deai-review', label: '去 AI 化', icon: Pencil },
  { href: '/settings', label: '设置', icon: Settings },
];

export function NavSidebar() {
  const pathname = usePathname();

  return (
    <aside className="flex h-screen w-56 flex-col border-r bg-card">
      <div className="flex h-14 items-center border-b px-4 font-semibold">
        BestNovel AI
      </div>
      <nav className="flex-1 space-y-1 p-3">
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
                  ? 'bg-primary text-primary-foreground'
                  : 'text-muted-foreground hover:bg-accent hover:text-foreground'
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
