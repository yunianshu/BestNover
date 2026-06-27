import type { Metadata } from 'next';
import { Inter } from 'next/font/google';
import './globals.css';
import { NavSidebar } from '@/components/layout/NavSidebar';

const inter = Inter({ subsets: ['latin'] });

export const metadata: Metadata = {
  title: 'BestNovel AI 长篇小说创作系统',
  description: 'AI 长篇小说创作工作台 MVP',
};

export default function RootLayout({
  children,
}: Readonly<{
  children: React.ReactNode;
}>) {
  return (
    <html lang="zh-CN">
      <body className={inter.className}>
        <div className="flex h-screen w-full overflow-hidden">
          <NavSidebar />
          <main className="flex-1 flex flex-col min-w-0 min-h-0 overflow-hidden bg-background">
            <div className="flex-1 min-h-0 overflow-auto p-6">{children}</div>
          </main>
        </div>
      </body>
    </html>
  );
}
