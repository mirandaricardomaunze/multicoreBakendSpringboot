import type { ReactNode } from 'react';
/**
 * Notas de Crédito e de Débito — CommercialNotesPanel + CommercialNotesOperationsCoordinator + DebitNoteFormDialog do desktop.
 */
import { useEffect, useMemo, useState } from 'react';
import { HiOutlineArrowPath, HiOutlinePlus, HiOutlinePrinter, HiOutlineXMark, HiOutlineCheck, HiOutlineTrash } from 'react-icons/hi2';
import { Button, ConfirmDialog, DataTable, Input, Modal, ReasonDialog, SearchInput, Select, StatusBadge, type Column, SelectionBar, FilterBar } from '@/components/ui';
import { useAction, useApi } from '@/hooks/api';
import { useSelfApproval } from '@/hooks/useAccess';
import { comercialCoreApi } from '@/api/modules/comercialCore';
import { comercialInvoicesApi } from '@/api/modules/comercialInvoices';
import { comercialCreditNotesApi, comercialDebitNotesApi } from '@/api/modules/comercialNotes';
import { fmtDateTime, fmtMoney, fmtNumber } from '@/lib/format';
import type { CreditNoteDTO, DebitNoteDTO, SensitiveDocumentType } from '@/contracts/generated';
import { docRef, toNum, useSensitivePrint, type CommercialLookups } from './shared';
import { LinesTable } from './OrderDialogs';
import { buyerName } from './InvoiceDialogs';
import { creditNoteDetails, debitNoteDetails } from '@/components/domain/documentDetails';

const CREDIT_REASONS: Record<string, string> = { RETURN: 'Devolução', DISCOUNT: 'Desconto', ERROR: 'Erro de faturação', CANCELLATION: 'Anulação' };
const DEBIT_REASONS: Record<string, string> = { FREIGHT: 'Frete', SURCHARGE: 'Sobretaxa', CORRECTION: 'Correcção', OTHER: 'Outro' };
const NOTE_STATUSES = [{ value: '', label: 'Todos os estados' }, { value: 'PENDING_APPROVAL', label: 'Pendente' }, { value: 'APPROVED', label: 'Aprovado' }, { value: 'REJECTED', label: 'Rejeitado' }];

type AnyNote = CreditNoteDTO | DebitNoteDTO;

function useNoteFilters<T extends AnyNote>(data: T[] | undefined) {
  const [q, setQ] = useState('');
  const [reason, setReason] = useState('');
  const [status, setStatus] = useState('');
  const rows = useMemo(() => (data ?? []).filter((n) => {
    if (reason && n.reason !== reason) return false;
    if (status && !(n.status === status || (status === 'PENDING_APPROVAL' && n.status === 'PENDING'))) return false;
    const t = q.trim().toLowerCase();
    return !t || [n.noteNumber, n.invoiceNumber, n.clientName].some((v) => (v ?? '').toLowerCase().includes(t));
  }), [data, q, reason, status]);
  return { q, setQ, reason, setReason, status, setStatus, rows };
}

function usePrintCounts(type: SensitiveDocumentType, ids: number[]) {
  const r = useApi(['comercial', 'print-status', type, ids.join(',')], () => comercialCoreApi.getPrintStatuses(type, ids), { enabled: ids.length > 0 });
  return (id?: number | null) => {
    if (r.isError) return 'Indisponível';
    const s = r.data?.find((x) => x.documentId === id);
    return !r.data ? '…' : !s || s.printCount === 0 ? 'Não impressa' : s.printCount === 1 ? '1 via' : `${s.printCount} vias`;
  };
}

/* ───────── Notas de Crédito ───────── */
export function CreditNotesTab({ lookups }: { lookups: CommercialLookups }) {
  const list = useApi(['comercial', 'credit-notes'], comercialCreditNotesApi.findByCompany);
  const f = useNoteFilters(list.data);
  const prints = usePrintCounts('CREDIT_NOTE', (list.data ?? []).map((n) => n.id!).filter(Boolean));
  const [sel, setSel] = useState<CreditNoteDTO | null>(null);
  const [approving, setApproving] = useState(false);
  const [rejecting, setRejecting] = useState(false);
  const [creating, setCreating] = useState(false);
  const sp = useSensitivePrint();
  const approve = useAction(() => comercialCreditNotesApi.approve(sel!.id!), {
    success: (a) => `Nota ${a.noteNumber} aprovada.${a.reason === 'RETURN' ? ` Stock devolvido ao armazém ${a.warehouseName ?? ''}.` : ''}`,
    invalidate: [['comercial', 'credit-notes'], ['comercial', 'invoices']], onSuccess: () => { setApproving(false); setSel(null); },
  });
  const reject = useAction((r: string) => comercialCreditNotesApi.reject(sel!.id!, r), {
    success: `Nota ${sel?.noteNumber} rejeitada.`, invalidate: [['comercial', 'credit-notes']], onSuccess: () => { setRejecting(false); setSel(null); },
  });
  const pending = sel?.status === 'PENDING_APPROVAL' || sel?.status === 'PENDING';
  const columns: Column<CreditNoteDTO>[] = [
    { key: 'noteNumber', header: 'Nº Nota' },
    { key: 'issueDate', header: 'Data', render: (n) => fmtDateTime(n.issueDate) },
    { key: 'invoiceNumber', header: 'Fatura' },
    { key: 'clientName', header: 'Cliente' },
    { key: 'reason', header: 'Motivo', value: (n) => CREDIT_REASONS[n.reason ?? ''] ?? n.reason },
    { key: 'warehouseName', header: 'Armazém', wideOnly: true },
    { key: 'totalAmount', header: 'Total', align: 'right', value: (n) => n.totalAmount, render: (n) => fmtMoney(n.totalAmount) },
    { key: 'status', header: 'Estado', value: (n) => n.status, render: (n) => <StatusBadge status={n.status} /> },
    { key: 'prints', header: 'Impressões', wideOnly: true, value: (n) => prints(n.id) },
    { key: 'bu', header: 'Negócio', wideOnly: true, value: (n) => n.businessUnitName || '—' },
  ];
  return (
    <>
      <NotesToolbar title="Notas de Crédito" onRefresh={() => void list.refetch()} onCreate={() => setCreating(true)}
        sel={sel} pending={pending}
        onPrint={() => void sp.print('CREDIT_NOTE', sel!.id!, `Nota de crédito ${sel!.noteNumber}`, () => comercialCreditNotesApi.render(sel!.id!), () => void list.refetch())}
        onReject={() => setRejecting(true)} onApprove={() => setApproving(true)} f={f} reasons={CREDIT_REASONS} />
      <DataTable details={creditNoteDetails} columns={columns} rows={f.rows} loading={list.isLoading} search={false} onRowClick={setSel} selectedKey={sel?.id ?? null} rowKey={(n) => n.id!} />
      <ConfirmDialog open={approving} tone="success" title="Aprovar Nota de Crédito" confirmLabel="Aprovar" loading={approve.isPending}
        message={`Aprovar a nota ${sel?.noteNumber}?${sel?.reason === 'RETURN' ? ' Por ser devolução, o stock regressa ao armazém.' : ''}`}
        onClose={() => setApproving(false)} onConfirm={() => approve.mutate()} />
      <ReasonDialog open={rejecting} title={`Rejeitar Nota ${sel?.noteNumber ?? ''}`} label="Motivo da rejeição" confirmLabel="Rejeitar" loading={reject.isPending}
        onClose={() => setRejecting(false)} onConfirm={(r) => reject.mutate(r)} />
      <CreditNoteForm open={creating} lookups={lookups} onClose={() => setCreating(false)} />
      {sp.dialog}
    </>
  );
}

function NotesToolbar({ title, onRefresh, onCreate, sel, pending, onPrint, onReject, onApprove, f, reasons }: {
  title: string; onRefresh: () => void; onCreate: () => void; sel: AnyNote | null; pending: boolean; onPrint: () => void; onReject: () => void; onApprove: () => void;
  f: ReturnType<typeof useNoteFilters>; reasons: Record<string, string>;
}) {
  const ownNote = useSelfApproval()(sel?.createdBy);
  return (
    <>
      {/* The tab label already names the screen: the title stays for screen readers and its buttons join the filter bar, so the table starts higher (WEB_UI_CONSISTENCY_SPEC §5). */}
      <h2 className="sr-only">{title}</h2>
      <NoteFilters f={f} reasons={reasons} actions={<>
          <Button variant="outline" icon={<HiOutlineArrowPath />} onClick={onRefresh}>Actualizar</Button>
          <Button variant="success" icon={<HiOutlinePlus />} onClick={onCreate}>Emitir Nota</Button>
      <SelectionBar inline primary={<Button size="sm" variant="success" disabled={!sel || !pending} disabledReason={ownNote} icon={<HiOutlineCheck />} onClick={onApprove}>Aprovar</Button>} label={sel ? <>Seleccionada: <b>{sel.noteNumber}</b></> : 'Seleccione uma nota na tabela.'}>
        <Button size="sm" variant="outline" disabled={!sel} icon={<HiOutlinePrinter />} onClick={onPrint}>Imprimir PDF</Button>
        <Button size="sm" variant="outline" disabled={!sel || !pending} disabledReason={ownNote} icon={<HiOutlineXMark />} onClick={onReject}>Rejeitar</Button>
      </SelectionBar></>} />
    </>
  );
}

function NoteFilters({ f, reasons, actions }: { f: ReturnType<typeof useNoteFilters>; reasons: Record<string, string>; actions?: ReactNode }) {
  return (
    <div className="mb-3">
      <FilterBar actions={actions}>
        <SearchInput value={f.q} onChange={f.setQ} placeholder="Nº nota, fatura ou cliente…" className="w-64" />
        <Select value={f.reason} onChange={(e) => f.setReason(e.target.value)} className="w-48"
          options={[{ value: '', label: 'Todos os motivos' }, ...Object.entries(reasons).map(([v, l]) => ({ value: v, label: l }))]} />
        <Select value={f.status} onChange={(e) => f.setStatus(e.target.value)} className="w-44" options={NOTE_STATUSES} />
      </FilterBar>
    </div>
  );
}

function CreditNoteForm({ open, lookups, onClose }: { open: boolean; lookups: CommercialLookups; onClose: () => void }) {
  const invoices = useApi(['comercial', 'invoices', 'all'], comercialInvoicesApi.getInvoicesByCompany, { enabled: open });
  const [invoiceId, setInvoiceId] = useState('');
  const [reason, setReason] = useState('RETURN');
  const [warehouseId, setWarehouseId] = useState('');
  const [desc, setDesc] = useState('');
  const [qty, setQty] = useState<Record<number, string>>({});
  useEffect(() => { if (open) { setReason('RETURN'); setDesc(''); setQty({}); setWarehouseId(String(lookups.warehouses[0]?.id ?? '')); } }, [open, lookups.warehouses]);
  useEffect(() => { if (open && !invoiceId && invoices.data?.length) setInvoiceId(String(invoices.data[0].id)); }, [open, invoices.data, invoiceId]);
  const invoice = invoices.data?.find((i) => String(i.id) === invoiceId);
  const returned = useApi(['comercial', 'credit-notes', 'returned', invoiceId], () => comercialCreditNotesApi.getReturnedQuantities(Number(invoiceId)), { enabled: open && !!invoiceId });
  const already = (lineId?: number | null) => returned.data?.find((r) => r.invoiceLineId === lineId)?.quantity ?? 0;

  const create = useAction(() => {
    const lines = (invoice?.lines ?? []).filter((l) => toNum(qty[l.id!]) > 0).map((l) => ({ invoiceLineId: l.id, quantity: toNum(qty[l.id!]) }));
    if (!invoice) throw new Error('Seleccione a fatura.');
    if (lines.length === 0) throw new Error('Indique uma quantidade a devolver em pelo menos uma linha.');
    return comercialCreditNotesApi.create({ invoiceId: invoice.id, reason, warehouseId: warehouseId ? Number(warehouseId) : null, description: desc.trim() || null, lines });
  }, { success: (n) => `${docRef('Nota', n.noteNumber)} emitida; pendente de aprovação.`, invalidate: [['comercial', 'credit-notes']], onSuccess: () => { setInvoiceId(''); onClose(); } });

  return (
    <Modal open={open} onClose={onClose} size="xl" title="Emitir Nota de Crédito"
      footer={<><Button variant="outline" onClick={onClose}>Cancelar</Button><Button loading={create.isPending} onClick={() => create.mutate()}>Emitir</Button></>}>
      <p className="mb-3 text-sm text-muted">Crédito sobre fatura (devolução/correcção)</p>
      {invoices.data && invoices.data.length === 0 ? <p className="text-sm text-amber-600">Registe pelo menos uma fatura antes de emitir uma nota.</p> : <>
        <div className="form-flow">
          <Select label="Fatura" value={invoiceId} onChange={(e) => { setInvoiceId(e.target.value); setQty({}); }}
            options={(invoices.data ?? []).map((i) => ({ value: String(i.id), label: `${i.invoiceNumber} — ${buyerName(i) ?? ''}` }))} />
          <Select label="Motivo" value={reason} onChange={(e) => setReason(e.target.value)} options={Object.entries(CREDIT_REASONS).map(([v, l]) => ({ value: v, label: l }))} />
          <Select label="Armazém (devolução)" value={warehouseId} onChange={(e) => setWarehouseId(e.target.value)} options={lookups.warehouses.map((w) => ({ value: String(w.id), label: w.name ?? '' }))} />
          <Input label="Descrição" value={desc} onChange={(e) => setDesc(e.target.value)} />
        </div>
        <div className="mt-3">
          <LinesTable headers={['Produto', 'Lote', 'Vendida', 'Devolvida', 'Restante', 'A devolver']}
            rows={(invoice?.lines ?? []).map((l) => {
              const rest = (l.quantity ?? 0) - already(l.id);
              return [l.productName, l.batchNumber ?? '—', fmtNumber(l.quantity), fmtNumber(already(l.id)), fmtNumber(rest),
                <Input key="q" type="number" min={0} max={rest} step="any" className="w-24" disabled={rest <= 0} value={qty[l.id!] ?? ''} onChange={(e) => setQty({ ...qty, [l.id!]: e.target.value })} />];
            })} />
        </div>
      </>}
    </Modal>
  );
}

/* ───────── Notas de Débito ───────── */
export function DebitNotesTab() {
  const list = useApi(['comercial', 'debit-notes'], comercialDebitNotesApi.findByCompany);
  const f = useNoteFilters(list.data);
  const prints = usePrintCounts('DEBIT_NOTE', (list.data ?? []).map((n) => n.id!).filter(Boolean));
  const [sel, setSel] = useState<DebitNoteDTO | null>(null);
  const [approving, setApproving] = useState(false);
  const [rejecting, setRejecting] = useState(false);
  const [creating, setCreating] = useState(false);
  const sp = useSensitivePrint();
  const approve = useAction(() => comercialDebitNotesApi.approve(sel!.id!), {
    success: `Nota ${sel?.noteNumber} aprovada.`, invalidate: [['comercial', 'debit-notes'], ['comercial', 'invoices']], onSuccess: () => { setApproving(false); setSel(null); },
  });
  const reject = useAction((r: string) => comercialDebitNotesApi.reject(sel!.id!, r), {
    success: `Nota ${sel?.noteNumber} rejeitada.`, invalidate: [['comercial', 'debit-notes']], onSuccess: () => { setRejecting(false); setSel(null); },
  });
  const pending = sel?.status === 'PENDING_APPROVAL' || sel?.status === 'PENDING';
  const columns: Column<DebitNoteDTO>[] = [
    { key: 'noteNumber', header: 'Nº Nota' },
    { key: 'issueDate', header: 'Data', render: (n) => fmtDateTime(n.issueDate) },
    { key: 'invoiceNumber', header: 'Fatura' },
    { key: 'clientName', header: 'Cliente' },
    { key: 'reason', header: 'Motivo', value: (n) => DEBIT_REASONS[n.reason ?? ''] ?? n.reason },
    { key: 'totalAmount', header: 'Total', align: 'right', value: (n) => n.totalAmount, render: (n) => fmtMoney(n.totalAmount) },
    { key: 'status', header: 'Estado', value: (n) => n.status, render: (n) => <StatusBadge status={n.status} /> },
    { key: 'prints', header: 'Impressões', wideOnly: true, value: (n) => prints(n.id) },
    { key: 'bu', header: 'Negócio', wideOnly: true, value: (n) => n.businessUnitName || '—' },
  ];
  return (
    <>
      <NotesToolbar title="Notas de Débito" onRefresh={() => void list.refetch()} onCreate={() => setCreating(true)} sel={sel} pending={pending}
        onPrint={() => void sp.print('DEBIT_NOTE', sel!.id!, `Nota de débito ${sel!.noteNumber}`, () => comercialDebitNotesApi.render(sel!.id!), () => void list.refetch())}
        onReject={() => setRejecting(true)} onApprove={() => setApproving(true)} f={f} reasons={DEBIT_REASONS} />
      <DataTable details={debitNoteDetails} columns={columns} rows={f.rows} loading={list.isLoading} search={false} onRowClick={setSel} selectedKey={sel?.id ?? null} rowKey={(n) => n.id!} />
      <ConfirmDialog open={approving} tone="success" title="Aprovar Nota de Débito" confirmLabel="Aprovar" loading={approve.isPending}
        message={`Aprovar a nota ${sel?.noteNumber}?`} onClose={() => setApproving(false)} onConfirm={() => approve.mutate()} />
      <ReasonDialog open={rejecting} title={`Rejeitar Nota ${sel?.noteNumber ?? ''}`} label="Motivo da rejeição" confirmLabel="Rejeitar" loading={reject.isPending}
        onClose={() => setRejecting(false)} onConfirm={(r) => reject.mutate(r)} />
      <DebitNoteForm open={creating} onClose={() => setCreating(false)} />
      {sp.dialog}
    </>
  );
}

function DebitNoteForm({ open, onClose }: { open: boolean; onClose: () => void }) {
  const invoices = useApi(['comercial', 'invoices', 'all'], comercialInvoicesApi.getInvoicesByCompany, { enabled: open });
  const [invoiceId, setInvoiceId] = useState('');
  const [reason, setReason] = useState('FREIGHT');
  const [desc, setDesc] = useState('');
  const [lines, setLines] = useState<Array<{ description: string; amount: string; taxRate: string }>>([]);
  useEffect(() => { if (open) { setReason('FREIGHT'); setDesc(''); setLines([{ description: '', amount: '0', taxRate: '0' }]); } }, [open]);
  useEffect(() => { if (open && !invoiceId && invoices.data?.length) setInvoiceId(String(invoices.data[0].id)); }, [open, invoices.data, invoiceId]);
  const create = useAction(() => {
    if (!invoiceId) throw new Error('Seleccione a fatura.');
    if (lines.length === 0) throw new Error('Adicione pelo menos uma linha.');
    if (lines.some((l) => !l.description.trim())) throw new Error('Descrição da linha não pode estar vazia.');
    return comercialDebitNotesApi.create({
      invoiceId: Number(invoiceId), reason, description: desc.trim() || null,
      // The IVA column is a percentage (16), as everywhere else; the server takes the fraction (0,16).
      lines: lines.map((l) => ({ description: l.description.trim(), amount: toNum(l.amount), taxRate: Number((toNum(l.taxRate) / 100).toFixed(6)) })),
    });
  }, { success: (n) => `${docRef('Nota', n.noteNumber)} emitida; pendente de aprovação.`, invalidate: [['comercial', 'debit-notes']], onSuccess: () => { setInvoiceId(''); onClose(); } });
  const set = (i: number, p: Partial<(typeof lines)[number]>) => setLines(lines.map((l, j) => (j === i ? { ...l, ...p } : l)));
  return (
    <Modal open={open} onClose={onClose} size="lg" title="Emitir Nota de Débito"
      footer={<><Button variant="outline" onClick={onClose}>Cancelar</Button><Button loading={create.isPending} onClick={() => create.mutate()}>Emitir</Button></>}>
      <p className="mb-3 text-sm text-muted">Débito adicional sobre fatura</p>
      <div className="form-flow">
        <Select label="Fatura" value={invoiceId} onChange={(e) => setInvoiceId(e.target.value)}
          options={(invoices.data ?? []).map((i) => ({ value: String(i.id), label: `${i.invoiceNumber} — ${buyerName(i) ?? ''}` }))} />
        <Select label="Motivo" value={reason} onChange={(e) => setReason(e.target.value)} options={Object.entries(DEBIT_REASONS).map(([v, l]) => ({ value: v, label: l }))} />
        <Input label="Descrição" value={desc} onChange={(e) => setDesc(e.target.value)} />
      </div>
      <div className="mb-2 mt-4 flex flex-wrap items-center justify-between gap-x-3 gap-y-2">
        <h4 className="text-sm font-semibold">Linhas</h4>
        <Button size="sm" variant="outline" icon={<HiOutlinePlus />} onClick={() => setLines([...lines, { description: '', amount: '0', taxRate: '0' }])}>Adicionar linha</Button>
      </div>
      <LinesTable headers={['Descrição', 'Valor', 'IVA (%)', 'Total', '']}
        rows={lines.map((l, i) => [
          <Input key="d" className="min-w-[11rem]" value={l.description} onChange={(e) => set(i, { description: e.target.value })} />,
          <Input key="a" type="number" step="0.01" className="w-32" value={l.amount} onChange={(e) => set(i, { amount: e.target.value })} />,
          <Input key="t" type="number" step="1" min={0} max={99} className="w-24" value={l.taxRate} onChange={(e) => set(i, { taxRate: e.target.value })} />,
          fmtMoney(toNum(l.amount) * (1 + toNum(l.taxRate) / 100)),
          <Button key="r" size="xs" variant="ghost" icon={<HiOutlineTrash className="text-red-500" />} onClick={() => setLines(lines.filter((_, j) => j !== i))} />])} />
    </Modal>
  );
}
