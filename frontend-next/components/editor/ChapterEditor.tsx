'use client';

import { useEditor, EditorContent } from '@tiptap/react';
import StarterKit from '@tiptap/starter-kit';
import { cn } from '@/lib/utils';

export interface ChapterEditorProps {
  value: string;
  onChange?: (value: string) => void;
  placeholder?: string;
  className?: string;
  readOnly?: boolean;
}

export function ChapterEditor({
  value,
  onChange,
  placeholder,
  className,
  readOnly,
}: ChapterEditorProps) {
  const editor = useEditor({
    extensions: [StarterKit],
    content: value,
    editable: !readOnly,
    onUpdate: ({ editor }) => {
      onChange?.(editor.getHTML());
    },
  });

  return (
    <div
      className={cn(
        'relative min-h-[300px] w-full rounded-md border border-input bg-background px-3 py-2 text-sm shadow-sm',
        className
      )}
    >
      <EditorContent
        editor={editor}
        className="h-full min-h-[300px] outline-none"
        placeholder={placeholder}
      />
    </div>
  );
}
