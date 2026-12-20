/** Mensagem em linha (InlineFeedbackPanel do desktop). */
import { cn } from '@/lib/cn';

export interface FeedbackMsg { tone: 'info' | 'success' | 'warning' | 'error'; text: string }

const CLS: Record<FeedbackMsg['tone'], string> = {
  info: 'border-blue-200 bg-blue-50 text-blue-700 dark:border-blue-900 dark:bg-blue-950/30 dark:text-blue-300',
  success: 'border-emerald-200 bg-emerald-50 text-emerald-700 dark:border-emerald-900 dark:bg-emerald-950/30 dark:text-emerald-300',
  warning: 'border-amber-200 bg-amber-50 text-amber-700 dark:border-amber-900 dark:bg-amber-950/30 dark:text-amber-300',
  error: 'border-red-200 bg-red-50 text-red-700 dark:border-red-900 dark:bg-red-950/30 dark:text-red-300',
};

export function Feedback({ msg }: { msg: FeedbackMsg | null }) {
  if (!msg) return null;
  return <div className={cn('mb-3 rounded-lg border px-3 py-2 text-sm', CLS[msg.tone])}>{msg.text}</div>;
}
