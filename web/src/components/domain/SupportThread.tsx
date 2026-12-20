/** Conversa de um pedido de suporte (empresa ↔ suporte da plataforma). */
import type { SupportMessageDTO } from '@/contracts/generated';
import { fmtDateTime } from '@/lib/format';

export function SupportThread({ messages }: { messages: SupportMessageDTO[] }) {
  if (!messages.length) return <p className="text-sm text-muted">(sem mensagens)</p>;
  return (
    <div className="space-y-2">
      {messages.map((m, i) => (
        <div key={m.id ?? i} className={`rounded-lg p-3 text-sm ${m.fromSuperAdmin ? 'bg-brand-50 dark:bg-brand-900/20' : 'bg-thead'}`}>
          <div className="mb-1 text-xs font-semibold text-muted">[{m.fromSuperAdmin ? 'Suporte' : 'Empresa'} · {m.author}] {m.createdAt ? fmtDateTime(m.createdAt) : ''}</div>
          <div className="whitespace-pre-wrap">{m.body}</div>
        </div>
      ))}
    </div>
  );
}
