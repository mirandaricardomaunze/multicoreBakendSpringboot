/** Suporte à Plataforma — ConfigSupportPanel / ConfigSupportTicketDialog do desktop. */
import { useState } from 'react';
import toast from 'react-hot-toast';
import { HiArrowPath, HiOutlineChatBubbleLeftRight, HiOutlinePlus } from 'react-icons/hi2';
import { Button, DataTable, EmptyState, ErrorState, FormGrid, Input, Loading, Modal, Select, StatusBadge, Textarea, type Column } from '@/components/ui';
import { useAction, useApi } from '@/hooks/api';
import { supportApi } from '@/api/modules/support';
import { useActiveCompany } from '@/auth/session';
import type { SupportSupportTicketDTO } from '@/contracts/generated';
import { SupportThread } from '@/components/domain/SupportThread';

const PRIORITIES = [{ value: 'LOW', label: 'Baixa' }, { value: 'NORMAL', label: 'Normal' }, { value: 'HIGH', label: 'Alta' }, { value: 'URGENT', label: 'Urgente' }];

export function SupportTab() {
  const role = useActiveCompany()?.role;
  const allowed = role === 'ADMIN' || role === 'MANAGER';
  const q = useApi(['config', 'support'], supportApi.listCompanyTickets, { enabled: allowed });
  const [selected, setSelected] = useState<SupportSupportTicketDTO | null>(null);
  const [dialog, setDialog] = useState<'new' | 'view' | null>(null);

  if (!allowed) return <EmptyState title="Apenas gestor/administrador pode gerir pedidos." />;
  const columns: Column<SupportSupportTicketDTO>[] = [
    { key: 'id', header: '#' },
    { key: 'subject', header: 'Assunto' },
    { key: 'priorityLabel', header: 'Prioridade' },
    { key: 'statusLabel', header: 'Estado', render: (t) => <StatusBadge status={t.status} /> },
    { key: 'messageCount', header: 'Mensagens', align: 'right' },
  ];
  const view = (t = selected) => { if (!t) return toast.error('Seleccione um pedido.'); setSelected(t); setDialog('view'); };

  if (q.error) return <ErrorState error={q.error} onRetry={() => q.refetch()} />;
  return (
    <>
      <DataTable columns={columns} rows={q.data} loading={q.isLoading} searchPlaceholder="Assunto, prioridade ou estado…"
        selectedKey={selected?.id ?? null} onRowClick={(t) => (selected?.id === t.id ? view(t) : setSelected(t))}
        toolbar={<>
          <Button size="sm" variant="outline" icon={<HiArrowPath />} onClick={() => q.refetch()}>Actualizar</Button>
          <Button size="sm" icon={<HiOutlineChatBubbleLeftRight />} onClick={() => view()}>Ver / Responder</Button>
          <Button size="sm" variant="success" icon={<HiOutlinePlus />} onClick={() => setDialog('new')}>Novo Pedido</Button>
        </>} />
      {dialog === 'new' && <NewTicketDialog onClose={() => setDialog(null)} />}
      {dialog === 'view' && selected && <TicketThreadDialog ticket={selected} onClose={() => setDialog(null)} />}
    </>
  );
}

function NewTicketDialog({ onClose }: { onClose: () => void }) {
  const [f, setF] = useState({ subject: '', priority: 'NORMAL', description: '' });
  const save = useAction(() => supportApi.openTicket({ subject: f.subject.trim(), description: f.description.trim(), priority: f.priority }),
    { success: `Pedido «${f.subject.trim()}» enviado ao suporte.`, invalidate: [['config', 'support']], onSuccess: onClose });
  return (
    <Modal open onClose={onClose} size="sm" title={<div>Novo Pedido de Assistência<div className="text-xs font-normal text-muted">Contactar o suporte da plataforma</div></div>}
      footer={<><Button variant="outline" onClick={onClose}>Cancelar</Button>
        <Button loading={save.isPending} onClick={() => (f.subject.trim() ? save.mutate() : toast.error('O assunto é obrigatório.'))}>Enviar</Button></>}>
      <FormGrid>
        <Input label="Assunto" required value={f.subject} onChange={(e) => setF({ ...f, subject: e.target.value })} />
        <Select label="Prioridade" value={f.priority} onChange={(e) => setF({ ...f, priority: e.target.value })} options={PRIORITIES} />
        <Textarea label="Descrição" rows={4} value={f.description} onChange={(e) => setF({ ...f, description: e.target.value })} />
      </FormGrid>
    </Modal>
  );
}

function TicketThreadDialog({ ticket, onClose }: { ticket: SupportSupportTicketDTO; onClose: () => void }) {
  const msgs = useApi(['config', 'support-messages', ticket.id], () => supportApi.listCompanyMessages(ticket.id!));
  const [reply, setReply] = useState('');
  const send = useAction(() => supportApi.addCompanyMessage(ticket.id!, reply.trim()),
    { success: 'Resposta enviada.', invalidate: [['config', 'support'], ['config', 'support-messages']], onSuccess: onClose });
  return (
    <Modal open onClose={onClose} size="md" title={<div>Pedido #{ticket.id} — {ticket.subject}<div className="text-xs font-normal text-muted">Histórico e resposta ao suporte</div></div>}
      footer={<><Button variant="outline" onClick={onClose}>Fechar</Button><Button loading={send.isPending} disabled={!reply.trim()} onClick={() => send.mutate()}>Enviar Resposta</Button></>}>
      {msgs.isLoading ? <Loading /> : msgs.error ? <ErrorState error={msgs.error} onRetry={() => msgs.refetch()} /> : <SupportThread messages={msgs.data ?? []} />}
      <div className="mt-3"><Textarea label="Responder (deixe vazio para só consultar)" value={reply} onChange={(e) => setReply(e.target.value)} /></div>
    </Modal>
  );
}
