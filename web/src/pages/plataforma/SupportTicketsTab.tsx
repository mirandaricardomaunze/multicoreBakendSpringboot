/** Assistência (superadmin) — PlatformSupportTicketsView. */
import { useMemo, useState } from 'react';
import toast from 'react-hot-toast';
import { HiArrowPath, HiOutlineChatBubbleLeftRight, HiOutlineQueueList } from 'react-icons/hi2';
import { Button, DataTable, ErrorState, Loading, Modal, Select, StatusBadge, Textarea, type Column } from '@/components/ui';
import { useAction, useApi } from '@/hooks/api';
import { platformApi } from '@/api/modules/platform';
import type { SupportSupportTicketDTO } from '@/contracts/generated';
import { TICKET_STATUSES } from './shared';
import { SupportThread } from '@/components/domain/SupportThread';

const PRIORITIES = ['Baixa', 'Normal', 'Alta', 'Urgente'];

export function SupportTicketsTab() {
  const q = useApi(['platform', 'tickets'], platformApi.listAllTickets);
  const [statusF, setStatusF] = useState('');
  const [prioF, setPrioF] = useState('');
  const [selected, setSelected] = useState<SupportSupportTicketDTO | null>(null);
  const [dialog, setDialog] = useState<'open' | 'status' | null>(null);

  const rows = useMemo(() => (q.data ?? []).filter((t) => (!statusF || t.statusLabel === statusF) && (!prioF || t.priorityLabel === prioF)), [q.data, statusF, prioF]);
  const need = (d: 'open' | 'status', t = selected) => {
    if (!t) { toast.error('Seleccione um pedido — escolha um pedido de assistência na lista.'); return; }
    setSelected(t); setDialog(d);
  };

  const columns: Column<SupportSupportTicketDTO>[] = [
    { key: 'id', header: '#' },
    { key: 'companyName', header: 'Empresa' },
    { key: 'subject', header: 'Assunto' },
    { key: 'priorityLabel', header: 'Prioridade' },
    { key: 'statusLabel', header: 'Estado', render: (t) => <StatusBadge status={t.status} /> },
    { key: 'assignee', header: 'Responsável', value: (t) => t.assignee ?? '—' },
    { key: 'messageCount', header: 'Mensagens', align: 'right' },
  ];

  if (q.error) return <ErrorState error={q.error} onRetry={() => q.refetch()} />;
  return (
    <>
      <DataTable columns={columns} rows={rows} loading={q.isLoading} searchPlaceholder="Empresa ou assunto…"
        selectedKey={selected?.id ?? null} onRowClick={(t) => (selected?.id === t.id ? need('open', t) : setSelected(t))}
        toolbar={<>
          <Select value={statusF} onChange={(e) => setStatusF(e.target.value)} placeholder="Todos os estados" options={TICKET_STATUSES.map((s) => ({ value: s.label, label: s.label }))} />
          <Select value={prioF} onChange={(e) => setPrioF(e.target.value)} placeholder="Todas as prioridades" options={PRIORITIES.map((p) => ({ value: p, label: p }))} />
          <Button size="sm" variant="outline" icon={<HiArrowPath />} onClick={() => q.refetch()}>Actualizar</Button>
          <Button size="sm" variant="outline" icon={<HiOutlineQueueList />} onClick={() => need('status')}>Mudar Estado</Button>
          <Button size="sm" icon={<HiOutlineChatBubbleLeftRight />} onClick={() => need('open')}>Abrir / Responder</Button>
        </>} />
      {selected && dialog === 'open' && <ConversationDialog ticket={selected} onClose={() => setDialog(null)} />}
      {selected && dialog === 'status' && <StatusDialog ticket={selected} onClose={() => setDialog(null)} />}
    </>
  );
}

function ConversationDialog({ ticket, onClose }: { ticket: SupportSupportTicketDTO; onClose: () => void }) {
  const msgs = useApi(['platform', 'ticket-messages', ticket.id], () => platformApi.listPlatformMessages(ticket.id!));
  const [reply, setReply] = useState('');
  const send = useAction(() => platformApi.addSuperAdminReply(ticket.id!, reply.trim()),
    { success: 'Resposta enviada.', invalidate: [['platform', 'tickets'], ['platform', 'ticket-messages']], onSuccess: onClose });
  return (
    <Modal open onClose={onClose} size="md" title={<div>Pedido #{ticket.id}<div className="text-xs font-normal text-muted">{ticket.subject}</div></div>}
      footer={<><Button variant="outline" onClick={onClose}>Fechar</Button>
        <Button loading={send.isPending} disabled={!reply.trim()} onClick={() => send.mutate()}>Enviar</Button></>}>
      {ticket.description && <p className="mb-3 whitespace-pre-wrap text-sm text-slate-600 dark:text-slate-300">{ticket.description}</p>}
      {msgs.isLoading ? <Loading /> : msgs.error ? <ErrorState error={msgs.error} onRetry={() => msgs.refetch()} /> : <SupportThread messages={msgs.data ?? []} />}
      <div className="mt-3"><Textarea label="Resposta (deixe vazio para só consultar)" value={reply} onChange={(e) => setReply(e.target.value)} /></div>
    </Modal>
  );
}

function StatusDialog({ ticket, onClose }: { ticket: SupportSupportTicketDTO; onClose: () => void }) {
  const [status, setStatus] = useState(ticket.status ?? 'OPEN');
  const save = useAction(() => platformApi.changeTicketStatus(ticket.id!, status), { success: 'Estado actualizado.', invalidate: [['platform', 'tickets']], onSuccess: onClose });
  return (
    <Modal open onClose={onClose} size="sm" title={<div>Mudar Estado<div className="text-xs font-normal text-muted">Pedido #{ticket.id}</div></div>}
      footer={<><Button variant="outline" onClick={onClose}>Cancelar</Button><Button loading={save.isPending} onClick={() => save.mutate()}>Guardar</Button></>}>
      <Select label="Estado" value={status} onChange={(e) => setStatus(e.target.value)} options={TICKET_STATUSES} />
    </Modal>
  );
}
