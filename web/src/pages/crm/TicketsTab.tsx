/** Pedidos de Assistência — CRMPanel.createTicketsTab + CrmTicketActions. */
import { useMemo, useState } from 'react';
import toast from 'react-hot-toast';
import { HiOutlineArrowPath, HiOutlineCheck, HiOutlineNoSymbol, HiOutlinePlus, HiOutlineUserPlus, HiOutlineArrowUturnLeft, HiOutlineFolderOpen } from 'react-icons/hi2';
import {
  Badge, Button, DataTable, DetailList, Input, Modal, ReasonDialog, SearchInput, Select, Textarea, type Column, type Tone, ActionMenu } from '@/components/ui';
import { useAction, useApi } from '@/hooks/api';
import { useCanChangeRecords } from '@/hooks/useAccess';
import { crmApi } from '@/api/modules/crm';
import { customersApi } from '@/api/modules/customers';
import type { CrmSupportTicketDTO } from '@/contracts/generated';
import { fmtDateTime } from '@/lib/format';
import { PERIOD_OPTIONS, inPeriod } from '@/lib/period';

/** Rótulos PT-MZ ↔ enum TicketPriority do backend. */
export const PRIORITIES = [
  { value: 'LOW', label: 'Baixa' }, { value: 'NORMAL', label: 'Normal' }, { value: 'HIGH', label: 'Alta' }, { value: 'URGENT', label: 'Urgente' },
];
const PRIORITY_TONES: Record<string, Tone> = { LOW: 'slate', NORMAL: 'blue', HIGH: 'amber', URGENT: 'red' };
const STATUS_TONES: Record<string, Tone> = { OPEN: 'blue', IN_PROGRESS: 'amber', RESOLVED: 'green', CANCELLED: 'red' };
const STATUS_FILTER = [
  { value: '', label: 'Todos os estados' }, { value: 'OPEN', label: 'Aberto' }, { value: 'IN_PROGRESS', label: 'Em curso' },
  { value: 'RESOLVED', label: 'Resolvido' }, { value: 'CANCELLED', label: 'Anulado' },
];

export function TicketsTab({ tickets, loading, onRefresh }: { tickets: CrmSupportTicketDTO[]; loading: boolean; onRefresh: () => void }) {
  // A seller only reads service requests (SellerWritePolicy): opening, assigning and closing them stay with management.
  const canChange = useCanChangeRecords();
  const [q, setQ] = useState('');
  const [status, setStatus] = useState('');
  const [priority, setPriority] = useState('');
  const [period, setPeriod] = useState('');
  const [creating, setCreating] = useState(false);
  const [open, setOpen] = useState<CrmSupportTicketDTO | null>(null);

  const rows = useMemo(() => {
    const term = q.trim().toLowerCase();
    return tickets.filter((t) => (!status || t.status === status) && (!priority || t.priority === priority) && inPeriod(t.createdAt, period)
      && (!term || [t.clientName, t.subject, t.assignedTechnician].some((v) => v?.toLowerCase().includes(term))));
  }, [tickets, q, status, priority, period]);

  const columns: Column<CrmSupportTicketDTO>[] = [
    { key: 'id', header: 'ID' },
    { key: 'createdAt', header: 'Data', render: (t) => fmtDateTime(t.createdAt) },
    { key: 'clientName', header: 'Cliente' },
    { key: 'subject', header: 'Assunto', render: (t) => <span className="font-medium">{t.subject}</span> },
    { key: 'priority', header: 'Prioridade', value: (t) => t.priorityLabel, render: (t) => <Badge tone={PRIORITY_TONES[t.priority ?? ''] ?? 'slate'}>{t.priorityLabel ?? t.priority}</Badge> },
    { key: 'assignedTechnician', header: 'Técnico', render: (t) => t.assignedTechnician || '—' },
    { key: 'status', header: 'Estado', value: (t) => t.statusLabel, render: (t) => <Badge tone={STATUS_TONES[t.status ?? ''] ?? 'slate'}>{t.statusLabel ?? t.status}</Badge> },
    { key: 'actions', header: '', align: 'right', sortable: false, render: (t) => <Button size="xs" variant="outline" icon={<HiOutlineFolderOpen />} onClick={() => setOpen(t)}>Abrir Pedido</Button> },
  ];

  return (
    <>
      <DataTable columns={columns} rows={rows} loading={loading} search={false} onRowClick={setOpen}
        toolbar={
          <>
            <SearchInput value={q} onChange={setQ} placeholder="Cliente, assunto ou técnico…" className="w-60" />
            <Select value={status} onChange={(e) => setStatus(e.target.value)} options={STATUS_FILTER} className="w-40" />
            <Select value={priority} onChange={(e) => setPriority(e.target.value)} className="w-44"
              options={[{ value: '', label: 'Todas as prioridades' }, ...[...PRIORITIES].reverse()]} />
            <Select value={period} onChange={(e) => setPeriod(e.target.value)} options={PERIOD_OPTIONS} className="w-40" />
            <Button variant="outline" size="sm" icon={<HiOutlineArrowPath />} onClick={onRefresh}>Actualizar</Button>
            {canChange && <Button variant="success" size="sm" icon={<HiOutlinePlus />} onClick={() => setCreating(true)}>Novo Pedido</Button>}
          </>
        } />
      {creating && <NewTicketDialog onClose={() => setCreating(false)} />}
      {open && <TicketDialog key={open.id ?? 0} ticket={open} onClose={() => setOpen(null)} />}
    </>
  );
}

function NewTicketDialog({ onClose }: { onClose: () => void }) {
  const clients = useApi(['customers', 'list'], customersApi.getClients);
  const [clientId, setClientId] = useState('');
  const [priority, setPriority] = useState('NORMAL');
  const [subject, setSubject] = useState('');
  const [technician, setTechnician] = useState('');
  const [description, setDescription] = useState('');
  const [errors, setErrors] = useState<{ subject?: string; description?: string; client?: string }>({});

  const list = clients.data ?? [];
  const selectedId = clientId ? Number(clientId) : list[0]?.id;
  const clientName = list.find((c) => c.id === selectedId)?.name;

  const create = useAction(
    () => crmApi.createTicket({ clientId: selectedId, subject: subject.trim(), description: description.trim(), priority, assignedTechnician: technician.trim() }),
    { success: `Pedido de assistência «${subject.trim()}» aberto para ${clientName}.`, invalidate: [['crm']], onSuccess: onClose },
  );

  const submit = () => {
    const e: typeof errors = {};
    if (!selectedId) e.client = 'Registe o cliente antes de abrir o pedido.';
    if (!subject.trim()) e.subject = 'O assunto é obrigatório.';
    if (!description.trim()) e.description = 'A descrição é obrigatória.';
    setErrors(e);
    if (Object.keys(e).length === 0) create.mutate();
  };

  return (
    <Modal open onClose={onClose} title="Novo Pedido de Assistência"
      footer={<><Button variant="outline" onClick={onClose}>Cancelar</Button><Button loading={create.isPending} onClick={submit}>Abrir Pedido</Button></>}>
      <div className="form-flow">
        <p className="text-sm text-muted">Registo de um pedido do cliente.</p>
        <Select label="Cliente" required value={selectedId ?? ''} onChange={(e) => setClientId(e.target.value)} disabled={clients.isLoading}
          error={errors.client ?? (list.length === 0 && !clients.isLoading ? 'Sem clientes registados.' : undefined)}
          options={list.map((c) => ({ value: c.id!, label: `${c.name}${c.taxId?.trim() ? ` — ${c.taxId}` : ''}` }))} />
        <Select label="Prioridade" value={priority} onChange={(e) => setPriority(e.target.value)} options={PRIORITIES} />
        <Input label="Assunto" required value={subject} onChange={(e) => setSubject(e.target.value)} error={errors.subject} />
        <Input label="Técnico responsável (opcional)" value={technician} onChange={(e) => setTechnician(e.target.value)} />
        <Textarea label="Descrição da avaria / pedido" required rows={5} value={description} onChange={(e) => setDescription(e.target.value)} error={errors.description} />
      </div>
    </Modal>
  );
}

type Transition = { status: 'IN_PROGRESS' | 'RESOLVED' | 'CANCELLED' | 'OPEN'; label: string };

function TicketDialog({ ticket, onClose }: { ticket: CrmSupportTicketDTO; onClose: () => void }) {
  const canChange = useCanChangeRecords();
  const [priority, setPriority] = useState(ticket.priority ?? 'NORMAL');
  const [technician, setTechnician] = useState(ticket.assignedTechnician ?? '');
  const [prompt, setPrompt] = useState<Transition | null>(null);

  const update = useAction(
    () => crmApi.updateTicket(ticket.id!, { priority, assignedTechnician: technician.trim() }),
    { success: `Pedido #${ticket.id} actualizado.`, invalidate: [['crm']], onSuccess: onClose },
  );
  const change = useAction(
    (v: { status: string; note: string | null }) => crmApi.changeTicketStatus(ticket.id!, { status: v.status, note: v.note }),
    {
      success: (u) => `Pedido #${ticket.id} ficou em '${u?.statusLabel ?? ''}'.`,
      invalidate: [['crm']],
      onSuccess: () => { setPrompt(null); onClose(); },
    },
  );

  const terminal = ticket.status === 'RESOLVED' || ticket.status === 'CANCELLED';
  const fire = (t: Transition) => {
    if (t.status === 'CANCELLED' || t.status === 'RESOLVED') setPrompt(t);
    else change.mutate({ status: t.status, note: null });
  };

  return (
    <>
      <Modal open onClose={onClose} title={`Pedido #${ticket.id}`} size="lg"
        footer={!canChange ? <Button variant="outline" onClick={onClose}>Fechar</Button> : (
          <div className="flex w-full flex-wrap justify-between gap-2">
            <div className="flex flex-wrap gap-2">
              <ActionMenu label="Estado">
                {ticket.status === 'OPEN' && <Button variant="secondary" icon={<HiOutlineUserPlus />} loading={change.isPending} onClick={() => fire({ status: 'IN_PROGRESS', label: 'Assumir' })}>Assumir</Button>}
                {!terminal && <Button variant="success" icon={<HiOutlineCheck />} onClick={() => fire({ status: 'RESOLVED', label: 'Resolver' })}>Resolver</Button>}
                {!terminal && <Button variant="danger" icon={<HiOutlineNoSymbol />} onClick={() => fire({ status: 'CANCELLED', label: 'Anular' })}>Anular</Button>}
                {terminal && <Button variant="secondary" icon={<HiOutlineArrowUturnLeft />} loading={change.isPending} onClick={() => fire({ status: 'OPEN', label: 'Reabrir' })}>Reabrir</Button>}
              </ActionMenu>
            </div>
            <div className="flex gap-2">
              <Button variant="outline" onClick={onClose}>Cancelar</Button>
              <Button loading={update.isPending} onClick={() => update.mutate()}>Gravar Atribuição</Button>
            </div>
          </div>
        )}>
        <div className="space-y-4">
          <p className="text-sm text-muted">{ticket.subject}</p>
          <DetailList items={[
            ['Cliente', ticket.clientName],
            ['Aberto em', fmtDateTime(ticket.createdAt)],
            ['Assunto', ticket.subject],
            ['Estado', ticket.statusLabel ?? ticket.status],
            ['Fechado em', ticket.resolvedAt ? fmtDateTime(ticket.resolvedAt) : '—'],
            ['Nota de fecho', ticket.closingNote || '—'],
          ]} />
          <div className="form-flow">
            <Select label="Prioridade" value={priority} disabled={!canChange} onChange={(e) => setPriority(e.target.value)} options={PRIORITIES} />
            <Input label="Técnico responsável" value={technician} readOnly={!canChange} onChange={(e) => setTechnician(e.target.value)} />
          </div>
          <Textarea label="Descrição" readOnly rows={5} value={ticket.description ?? ''} />
        </div>
      </Modal>
      <ReasonDialog open={!!prompt} onClose={() => setPrompt(null)} loading={change.isPending}
        title={`${prompt?.label ?? ''} — Pedido #${ticket.id}`}
        label={prompt?.status === 'CANCELLED' ? 'Motivo da anulação' : 'Nota de fecho (opcional)'}
        required={prompt?.status === 'CANCELLED'} confirmLabel={prompt?.label}
        onConfirm={(note) => {
          if (!prompt) return;
          if (prompt.status === 'CANCELLED' && !note) { toast.error('Indique o motivo da anulação.'); return; }
          change.mutate({ status: prompt.status, note: note || (prompt.status === 'RESOLVED' ? '' : null) });
        }} />
    </>
  );
}
