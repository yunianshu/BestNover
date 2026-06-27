'use client';

import { useEffect, useState } from 'react';
import Link from 'next/link';
import { useParams, usePathname } from 'next/navigation';
import { BookOpen, ListChecks, FileText, Users, Eye, ListTodo, CheckCircle, Sparkles, ArrowLeft } from 'lucide-react';
import { getProject } from '@/lib/api/projects';
import { Project } from '@/lib/types';
import { Badge } from '@/components/ui/badge';
import { cn } from '@/lib/utils';

const TABS = [
  { section: 'bible', label: '圣经', icon: BookOpen },
  { section: 'outlines', label: '大纲', icon: ListChecks },
  { section: 'chapters', label: '章节', icon: FileText },
  { section: 'characters', label: '角色', icon: Users },
  { section: 'foreshadowings', label: '伏笔', icon: Eye },
  { section: 'tasks', label: '任务', icon: ListTodo },
  { section: 'quality-review', label: '质量审稿', icon: CheckCircle },
  { section: 'deai-review', label: '去AI化', icon: Sparkles },
];

export default function ProjectLayout({ children }: { children: React.ReactNode }) {
  const params = useParams();
  const id = Number(params.id);
  const pathname = usePathname();
  const [project, setProject] = useState<Project | null>(null);

  useEffect(() => {
    if (!id) return;
    getProject(id).then(setProject).catch(() => setProject(null));
  }, [id]);

  return (
    <div className="space-y-4">
      {/* 项目头部 */}
      <div className="flex items-center gap-3">
        <Link href="/projects" className="text-muted-foreground hover:text-foreground inline-flex items-center gap-1 text-sm">
          <ArrowLeft className="h-4 w-4" /> 项目
        </Link>
        <span className="text-muted-foreground">/</span>
        <h1 className="text-xl font-bold tracking-tight">{project?.name ?? `项目 ${id}`}</h1>
        {project?.genre && <Badge variant="secondary">{project.genre}</Badge>}
        {project?.status && <Badge variant="outline">{project.status}</Badge>}
      </div>

      {/* 子导航 tabs */}
      <nav className="flex flex-wrap gap-1 border-b">
        {TABS.map((t) => {
          const Icon = t.icon;
          const href = `/projects/${id}/${t.section}`;
          const active = pathname === href || pathname.startsWith(`${href}/`);
          const isHome = pathname === `/projects/${id}`;
          const homeActive = isHome && t.section === 'bible' ? false : active;
          return (
            <Link
              key={t.section}
              href={href}
              className={cn(
                'inline-flex items-center gap-1.5 px-3 py-2 text-sm font-medium border-b-2 -mb-px transition-colors',
                homeActive
                  ? 'border-primary text-primary'
                  : 'border-transparent text-muted-foreground hover:text-foreground'
              )}
            >
              <Icon className="h-4 w-4" />
              {t.label}
            </Link>
          );
        })}
      </nav>

      <div>{children}</div>
    </div>
  );
}
