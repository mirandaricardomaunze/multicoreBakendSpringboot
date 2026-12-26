/** Folhas de Obra — CRMPanel.createWorkSheetsTab + CrmWorkSheetActions. */
import { useMemo, useState } from 'react';
import toast from 'react-hot-toast';
import {
  HiOutlineArrowPath, HiOutlineBanknotes, HiOutlineDocumentCheck, HiOutlineNoSymbol, HiOutlinePencil, HiOutlinePlus, HiOutlinePrinter,
} from 'react-icons/hi2';
import { Badge, Button, ConfirmDialog, DataTable, Input, Modal, ReasonDialog, SearchInput, Select, type Column, type Tone } from '@/components/ui';
import { useAction, useApi } from '@/hooks/api';
import { useCanChangeRecords } from '@/hooks/useAccess';
import { openBlob } from '@/api/http';
import { crmApi } from '@/api/modules/crm';
import type { CrmSupportTicketDTO, WorkSheetDTO } from '@/contracts/generated';
import { fmtDateTime, fmtMoney, fmtNumber } from '@/lib/format';
import { PERIOD_OPTIONS, inPeriod } from '@/lib/period';

/** WorkSheetDTO.statusLabel() (método Java, não serializado). */
function wsStatus(ws: WorkSheetDTO): { label: string; tone: Tone } {
  if (ws.voided) return { label: 'Anulada', tone: 'red' };
  return ws.isBilled ? { label: 'Faturada', tone: 'green' } : { label: 'Por faturar', tone: 'amber' };
}

export function WorkSheetsTab({ worksheets, tickets, loading, onRefresh }: {
  worksheets: WorkSheetDTO[]; tickets: CrmSupportTicketDTO[]; loading: boolean; onRefresh: () => void;
}) {
  // A seller reads and prints work sheets; registering, correcting, voiding and billing stay with management (SellerWritePolicy).
  const canChange = useCanChangeRecords();
  const [q, setQ] = useState('');
  const [status, setStatus] = useState('');
  const [period, setPeriod] = useState('');
  const [registering, setRegistering] = useState(false);
  const [editing, setEditing] = useState<WorkSheetDTO | null>(null);
  const [voiding, setVoiding] = useState<WorkSheetDTO | null>(null);
  const [billing, setBilling] = useState<WorkSheetDTO | null>(null);
  const [rateOpen, setRateOpen] = useState(false);

  const openTickets = useMemo(() => tickets.filter((t) => t.status === 'OPEN' || t.status === 'IN_PROGRESS'), [tickets]);
  const rows = useMemo(() => {
    const term = q.trim().toLowerCase();
    return worksheets.filter((w) => (!status || wsStatus(w).label === status) && inPeriod(w.createdAt, period)
      && (!term || [w.clientName, w.technicianName].some((v) => v?.toLowerCase().includes(term))));
  }, [worksheets, q, status, period]);

  const print = useAction((ws: WorkSheetDTO) => openBlob(crmApi.workSheetPdf(ws.id!)));
  const voidWs = useAction((v: { ws: WorkSheetDTO; reason: string }) => crmApi.voidWorkSheet(v.ws.id!, { reason: v.reason }), {
    success: () => `Folha #${voiding?.id} anulada; o pedido associado voltou a ficar aberto quando aplicável.`,
    invalidate: [['crm']], onSuccess: () => setVoiding(null),
  });
  const bill = useAction((ws: WorkSheetDTO) => crmApi.billWorkSheet(ws.id!), {
    success: () => `Folha de obra faturada; foi gerada uma fatura comercial para ${billing?.clientName}.`,
    invalidate: [['crm']], onSuccess: () => setBilling(null),
  });

  /** CrmWorkSheetActions.assertEditable */
  const editable = (ws: WorkSheetDTO, action: string) => {
    if (ws.isBilled) { toast.error(`Folha já faturada: a folha não pode ser ${action}. Emita uma nota de crédito da fatura.`); return false; }
    if (ws.voided) { toast.error('Esta folha de obra já está anulada.'); return false; }
    return true;
  };
  const startBill = (ws: WorkSheetDTO) => {
    if (ws.voided) { toast.error('Esta folha de obra está anulada.'); return; }
    if (ws.isBilled) { toast.error('Esta folha de obra já foi faturada.'); return; }
    setBilling(ws);
  };
  const startRegister = () => {
    if (openTickets.length === 0) { toast.error('Não existem pedidos em aberto para registar trabalho.'); return; }
    setRegistering(true);
  };

  const columns: Column<WorkSheetDTO>[] = [
    { key: 'id', header: 'ID' },
    { key: 'createdAt', header: 'Data', render: (w) => fmtDateTime(w.createdAt) },
    { key: 'clientName', header: 'Cliente' },
    { key: 'technicianName', header: 'Técnico' },
    { key: 'hoursWorked', header: 'Horas', align: 'right', render: (w) => `${fmtNumber(w.hoursWorked ?? 0)} h` },
    { key: 'hourlyRate', header: 'Tarifa/h', align: 'right', render: (w) => fmtMoney(w.hourlyRate ?? 0) },
    { key: 'totalValue', header: 'Total', align: 'right', render: (w) => <span className="font-semibold">{fmtMoney(w.totalValue ?? 0)}</span> },
    { key: 'status', header: 'Estado', value: (w) => wsStatus(w).label, render: (w) => { const s = wsStatus(w); return <Badge tone={s.tone}>{s.label}</Badge>; } },
    {
      key: 'actions', header: '', align: 'right', sortable: false,
      render: (w) => (
        <div className="flex justify-end gap-1">
          <Button size="xs" variant="ghost" icon={<HiOutlinePrinter />} title="Imprimir PDF" loading={print.isPending && print.variables?.id === w.id} onClick={() => print.mutate(w)} />
          {canChange && !w.voided && !w.isBilled && (
            <>
              <Button size="xs" variant="ghost" icon={<HiOutlinePencil />} title="Corrigir" onClick={() => editable(w, 'corrigida') && setEditing(w)} />
              <Button size="xs" variant="ghost" icon={<HiOutlineNoSymbol className="text-red-600" />} title="Anular" onClick={() => editable(w, 'anulada') && setVoiding(w)} />
              <Button size="xs" variant="primary" icon={<HiOutlineDocumentCheck />} onClick={() => startBill(w)}>Faturar</Button>
            </>
          )}
        </div>
      ),
    },
  ];

  return (
    <>
      <DataTable columns={columns} rows={rows} loading={loading} search={false}
        toolbar={
          <>
            <SearchInput value={q} onChange={setQ} placeholder="Cliente ou técnico…" className="w-56" />
            <Select value={status} onChange={(e) => setStatus(e.target.value)} className="w-40"
              options={[{ value: '', label: 'Todos os estados' }, { value: 'Por faturar', label: 'Por faturar' }, { value: 'Faturada', label: 'Faturada' }, { value: 'Anulada', label: 'Anulada' }]} />
            <Select value={period} onChange={(e) => setPeriod(e.target.value)} options={PERIOD_OPTIONS} className="w-40" />
            <Button variant="outline" size="sm" icon={<HiOutlineArrowPath />} onClick={onRefresh}>Actualizar</Button>
            {canChange && <Button variant="outline" size="sm" icon={<HiOutlineBanknotes />} onClick={() => setRateOpen(true)}>Tarifa/hora</Button>}
            {canChange && <Button variant="success" size="sm" icon={<HiOutlinePlus />} onClick={startRegister}>Registar Folha de Obra</Button>}
          </>
        } />

      {registering && <WorkSheetForm openTickets={openTickets} onClose={() => setRegistering(false)} />}
      {editing && <WorkSheetForm key={editing.id ?? 0} existing={editing} openTickets={[]} onClose={() => setEditing(null)} />}
      {rateOpen && <HourlyRateDialog onClose={() => setRateOpen(false)} />}

      <ReasonDialog open={!!voiding} onClose={() => setVoiding(null)} loading={voidWs.isPending}
        title={`Anular Folha de Obra #${voiding?.id ?? ''}`} label="Motivo da anulação" confirmLabel="Anular"
        onConfirm={(reason) => voiding && voidWs.mutate({ ws: voiding, reason })} />
      <ConfirmDialog open={!!billing} onClose={() => setBilling(null)} loading={bill.isPending} tone="primary"
        title="Faturar Folha de Obra" confirmLabel="Faturar"
        message={`Gerar a fatura comercial da folha #${billing?.id} (${billing?.clientName}) no valor de ${fmtMoney(billing?.totalValue ?? 0)} sem IVA?`}
        onConfirm={() => billing && bill.mutate(billing)} />
    </>
  );
}

function parseNonNegative(raw: string): number | null {
  const t = raw.trim().replace(',', '.');
  if (!t) return null;
  const n = Number(t);
  return Number.isFinite(n) && n >= 0 ? n : NaN;
}

function WorkSheetForm({ existing, openTickets, onClose }: { existing?: WorkSheetDTO; openTickets: CrmSupportTicketDTO[]; onClose: () => void }) {
  const [ticketId, setTicketId] = useState(String(openTickets[0]?.id ?? ''));
  const [technician, setTechnician] = useState(existing?.technicianName ?? '');
  const [hours, setHours] = useState(existing ? String(existing.hoursWorked ?? 0) : '1.0');
  const [description, setDescription] = useState(existing?.description ?? '');
  const [parts, setParts] = useState(existing?.partsUsed ?? '');
  const [partsCost, setPartsCost] = useState(existing ? String(existing.partsCost ?? 0) : '0.00');
  const [errors, setErrors] = useState<Record<string, string>>({});

  const ticket = openTickets.find((t) => String(t.id) === ticketId);
  const save = useAction(
    (body: { technicianName: string; hoursWorked: number; description: string; partsUsed: string; partsCost: number }) =>
      existing ? crmApi.updateWorkSheet(existing.id!, body) : crmApi.createWorkSheet({ ticketId: Number(ticketId), ...body }),
    {
      success: existing
        ? `Folha de obra ${existing.id} de ${existing.clientName} corrigida.`
        : `Folha de obra do pedido ${ticket?.id} («${ticket?.subject}») gravada; o pedido ficou resolvido.`,
      invalidate: [['crm']], onSuccess: onClose,
    },
  );

  const submit = () => {
    const e: Record<string, string> = {};
    if (!technician.trim()) e.technician = 'O nome do técnico é obrigatório.';
    const h = parseNonNegative(hours);
    if (h === null || Number.isNaN(h)) e.hours = 'As horas devem ser um número positivo (ex.: 2.5).';
    if (!description.trim()) e.description = 'A descrição do serviço é obrigatória.';
    const cost = parseNonNegative(partsCost);
    if (cost !== null && Number.isNaN(cost)) e.partsCost = 'O custo das peças não pode ser negativo.';
    setErrors(e);
    if (Object.keys(e).length) return;
    save.mutate({ technicianName: technician.trim(), hoursWorked: h!, description: description.trim(), partsUsed: parts.trim(), partsCost: cost ?? 0 });
  };

  return (
    <Modal open onClose={onClose} title={existing ? `Corrigir Folha de Obra #${existing.id}` : 'Registar Folha de Obra'}
      footer={<><Button variant="outline" onClick={onClose}>Cancelar</Button><Button loading={save.isPending} onClick={submit}>Gravar</Button></>}>
      <div className="form-flow">
        <p className="text-sm text-muted">{existing ? 'Só folhas por faturar podem ser corrigidas.' : 'Fecho de pedido de assistência.'}</p>
        {existing ? (
          <>
            <Input label="Pedido" readOnly value={`#${existing.ticketId} — ${existing.subject ?? ''}`} />
            <Input label="Cliente" readOnly value={existing.clientName ?? ''} />
          </>
        ) : (
          <Select label="Pedido Associado" value={ticketId} onChange={(e) => setTicketId(e.target.value)}
            options={openTickets.map((t) => ({ value: t.id!, label: `#${t.id} - ${t.clientName}: ${t.subject}` }))} />
        )}
        <Input label="Técnico" required value={technician} onChange={(e) => setTechnician(e.target.value)} error={errors.technician} />
        <Input label="Horas Executadas" required inputMode="decimal" value={hours} onChange={(e) => setHours(e.target.value)} error={errors.hours} />
        <Input label="Descrição do Serviço" required value={description} onChange={(e) => setDescription(e.target.value)} error={errors.description} />
        <Input label="Peças Substituídas" value={parts} onChange={(e) => setParts(e.target.value)} />
        <Input label="Custo Peças (MT)" inputMode="decimal" value={partsCost} onChange={(e) => setPartsCost(e.target.value)} error={errors.partsCost} />
      </div>
    </Modal>
  );
}

function HourlyRateDialog({ onClose }: { onClose: () => void }) {
  const settings = useApi(['crm', 'settings'], crmApi.getSettings);
  const [rate, setRate] = useState<string | null>(null);
  const [error, setError] = useState<string>();
  const value = rate ?? (settings.data?.hourlyRate != null ? String(settings.data.hourlyRate) : '');

  const save = useAction((hourlyRate: number) => crmApi.updateSettings({ hourlyRate }), {
    success: `Tarifa horária de «${settings.data?.labourProductName ?? ''}» actualizada.`,
    invalidate: [['crm']], onSuccess: onClose,
  });

  const submit = () => {
    const n = parseNonNegative(value);
    if (n === null || Number.isNaN(n) || n <= 0) { setError('A tarifa horária tem de ser maior que zero.'); return; }
    setError(undefined);
    save.mutate(n);
  };

  return (
    <Modal open onClose={onClose} title="Tarifa da Assistência Técnica" size="sm"
      footer={<><Button variant="outline" onClick={onClose}>Cancelar</Button><Button loading={save.isPending} disabled={!settings.data} onClick={submit}>Gravar</Button></>}>
      <div className="space-y-3">
        <p className="text-sm text-muted">Aplica-se às folhas registadas a partir de agora. As folhas já registadas, faturadas ou não, mantêm a tarifa da data do trabalho.</p>
        {settings.error ? <p className="text-sm text-red-600">Não foi possível ler a tarifa: {settings.error.message}</p> : (
          <>
            <Input label="Serviço faturado" readOnly value={settings.data ? `${settings.data.labourProductName ?? ''} (${settings.data.labourSku ?? ''})` : 'A ler a tarifa…'} />
            <Input label="Tarifa por hora (MT)" inputMode="decimal" value={value} onChange={(e) => setRate(e.target.value)} error={error} />
          </>
        )}
      </div>
    </Modal>
  );
}
