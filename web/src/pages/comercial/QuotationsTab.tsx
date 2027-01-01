/**
 * Cotações — QuotationsPanel + QuotationEditorForm/HeaderForm + QuotationOperationsCoordinator do desktop.
 * Ciclo: DRAFT → SENT → ACCEPTED → CONVERTED (encomenda ou fatura) / REJECTED / CANCELLED.
 */
import { useMemo, useState } from 'react';
import { OwnDocumentsNotice } from '@/components/domain/OwnDocumentsNotice';
import toast from 'react-hot-toast';
import {
  HiOutlineArrowPath, HiOutlinePlus, HiOutlinePrinter, HiOutlinePencil, HiOutlinePaperAirplane, HiOutlineCalendarDays,
  HiOutlineXMark, HiOutlineCheck, HiOutlineNoSymbol, HiOutlineArrowsRightLeft, HiOutlineBanknotes, HiOutlineArrowLeft,
} from 'react-icons/hi2';
import {
  Badge, Button, Card, ConfirmDialog, DataTable, FormGrid, Input, Modal, ReasonDialog, SearchInput, Select, StatusBadge, type Column, SelectionBar, FilterBar,
} from '@/components/ui';
import { useAction, useApi } from '@/hooks/api';
import { useCanChangeRecords, useCanIssueSalesDocuments } from '@/hooks/useAccess';
import { errorText } from '@/api/http';
import { activeCompanyId } from '@/api/modules/comercialCore';
import { comercialQuotationsApi } from '@/api/modules/comercialQuotations';
import { fmtDate, fmtMoney, today } from '@/lib/format';
import type { CreateQuotationLineRequest, QuotationDTO } from '@/contracts/generated';
import {
  ChoiceDialog, LineItemsEditor, blankToNull, clientOptions, effectiveClientId, newLine, openPdf, pendingInvoiceMessage,
  toNum, validateLines, type CommercialLookups, type DraftLine,
} from './shared';
import { PERIOD_OPTIONS, inPeriod } from '@/lib/period';
import { quotationDetails } from '@/components/domain/documentDetails';

const DEFAULT_VALIDITY_DAYS = 30;
const Q_STATUSES = [['DRAFT', 'Rascunho'], ['SENT', 'Enviada'], ['ACCEPTED', 'Aceite'], ['REJECTED', 'Recusada'], ['CONVERTED', 'Convertida'], ['CANCELLED', 'Cancelada']];
/** Same words as the messages and the filter (QuotationStatus on the server); the generic badge said "Rejeitado". */
const Q_LABEL: Record<string, string> = Object.fromEntries(Q_STATUSES);
const INV = [['comercial', 'quotations'], ['comercial', 'orders'], ['comercial', 'invoices']];

export default function QuotationsTab({ lookups }: { lookups: CommercialLookups }) {
  const list = useApi(['comercial', 'quotations'], comercialQuotationsApi.getQuotationsByCompany);
  // A seller creates quotations and converts them into orders, but never changes, decides or cancels one (2026-12-26).
  const issues = useCanIssueSalesDocuments();
  const canChange = useCanChangeRecords();
  const [q, setQ] = useState('');
  const [bu, setBu] = useState('');
  const [status, setStatus] = useState('');
  const [period, setPeriod] = useState('');
  const [sel, setSel] = useState<QuotationDTO | null>(null);
  const [editor, setEditor] = useState<{ q: QuotationDTO | null } | null>(null);
  const [rejecting, setRejecting] = useState(false);
  const [confirm, setConfirm] = useState<'cancel' | 'convert' | 'invoice' | null>(null);
  const [extend, setExtend] = useState<string | null>(null);
  const [printFmt, setPrintFmt] = useState(false);

  const rows = useMemo(() => (list.data ?? []).filter((x) => {
    if (bu && (x.businessUnitName || '—') !== bu) return false;
    if (status && x.status !== status) return false;
    if (!inPeriod(x.quotationDate, period)) return false;
    const t = q.trim().toLowerCase();
    return !t || [x.quotationNumber, x.clientName, x.walkInName, x.clientTaxId].some((v) => (v ?? '').toLowerCase().includes(t));
  }), [list.data, bu, status, period, q]);
  const buNames = useMemo(() => [...new Set((list.data ?? []).map((x) => x.businessUnitName).filter(Boolean) as string[])].sort(), [list.data]);

  type OpKind = 'send' | 'accept' | 'cancel' | 'convert' | 'invoice' | 'reject' | 'extend';
  const op = useAction(async ({ kind, arg }: { kind: OpKind; arg?: string }): Promise<string> => {
    const id = sel!.id!;
    const n = sel!.quotationNumber;
    switch (kind) {
      case 'send': await comercialQuotationsApi.sendQuotation(id); return `Cotação ${n} marcada como enviada ao cliente.`;
      case 'accept': await comercialQuotationsApi.acceptQuotation(id); return `Cotação ${n} aceite; pode agora convertê-la em encomenda.`;
      case 'cancel': await comercialQuotationsApi.cancelQuotation(id); return `Cotação ${n} cancelada.`;
      case 'reject': await comercialQuotationsApi.rejectQuotation(id, arg ?? ''); return `Cotação ${n} registada como recusada.`;
      case 'extend': { const u = await comercialQuotationsApi.extendQuotationValidity(id, arg ?? ''); return `Cotação ${n} válida até ${fmtDate(u.validUntil)}.`; }
      case 'convert': { const o = await comercialQuotationsApi.convertQuotation(id); return `Cotação ${n} convertida na encomenda ${o.orderNumber}; total ${fmtMoney(o.totalAmount)}, pendente de aprovação.`; }
      case 'invoice': {
        const i = await comercialQuotationsApi.convertQuotationToInvoice(id);
        const pending = pendingInvoiceMessage(i);
        return pending ? `Cotação ${n} convertida. ${pending}` : `Cotação ${n} convertida na fatura ${i.invoiceNumber}; total ${fmtMoney(i.totalAmount)}.`;
      }
    }
  }, { success: (m) => m, invalidate: INV, onSuccess: () => { setConfirm(null); setRejecting(false); setExtend(null); setSel(null); } });
  const run = (kind: OpKind, arg?: string) => op.mutate({ kind, arg });

  const openSelected = async () => {
    try { setEditor({ q: await comercialQuotationsApi.getQuotationById(sel!.id!) }); } catch (e) { toast.error(errorText(e)); }
  };

  if (editor) return <QuotationEditor lookups={lookups} loaded={editor.q} onClose={() => { setEditor(null); void list.refetch(); }} />;

  const columns: Column<QuotationDTO>[] = [
    { key: 'quotationNumber', header: 'Nº Cotação' },
    { key: 'quotationDate', header: 'Data', render: (x) => fmtDate(x.quotationDate) },
    { key: 'client', header: 'Cliente', value: (x) => x.walkInName || x.clientName },
    { key: 'clientTaxId', header: 'NUIT', wideOnly: true },
    { key: 'totalAmount', header: 'Total', align: 'right', render: (x) => fmtMoney(x.totalAmount), value: (x) => x.totalAmount },
    { key: 'status', header: 'Estado', value: (x) => x.status, render: (x) => <StatusBadge status={x.status} label={Q_LABEL[x.status ?? '']} /> },
    { key: 'validUntil', header: 'Validade', value: (x) => x.validUntil,
      render: (x) => <span className={x.expired ? 'text-red-600' : ''}>{fmtDate(x.validUntil)}{x.expired ? ' (caducada)' : ''}</span> },
    { key: 'orderNumber', header: 'Encomenda', value: (x) => x.orderNumber ?? x.invoiceNumber ?? '—' },
    { key: 'bu', header: 'Negócio', wideOnly: true, value: (x) => x.businessUnitName || '—' },
  ];
  const s = sel?.status;
  const dis = !sel || op.isPending;
  // Same open states as QuotationStatus.isOpen() on the server: a converted, rejected or cancelled quotation can no
  // longer be decided, extended or converted again (the server refuses it, so the buttons are not offered).
  const open = s === 'DRAFT' || s === 'SENT' || s === 'ACCEPTED';

  return (
    <>
      {/* The tab label already names the screen: the title stays for screen readers and its buttons join the filter bar, so the table starts higher (WEB_UI_CONSISTENCY_SPEC §5). */}
      <h2 className="sr-only">Cotações / Propostas</h2>
      <OwnDocumentsNotice />
      <FilterBar className="mb-3" actions={<>
          <Button variant="outline" icon={<HiOutlineArrowPath />} onClick={() => void list.refetch()}>Actualizar</Button>
          <Button variant="success" icon={<HiOutlinePlus />} onClick={() => setEditor({ q: null })}>Nova Cotação</Button>
          <SelectionBar inline primary={<Button size="sm" variant="primary" disabled={dis || !open} icon={<HiOutlineArrowsRightLeft />} onClick={() => setConfirm('convert')}>Converter em Encomenda</Button>} label={sel ? <>Seleccionada: <b>{sel.quotationNumber}</b> {sel.expired && <Badge tone="red">Caducada</Badge>}</> : 'Seleccione uma cotação na tabela.'}>
            <Button size="sm" variant="outline" disabled={dis} icon={<HiOutlinePrinter />} onClick={() => setPrintFmt(true)}>Imprimir</Button>
            <Button size="sm" variant="outline" disabled={dis} icon={<HiOutlinePencil />} onClick={() => void openSelected()}>Editar / Consultar</Button>
            {canChange && <>
            <Button size="sm" variant="outline" disabled={dis || s !== 'DRAFT'} icon={<HiOutlinePaperAirplane />} onClick={() => run('send')}>Marcar como enviada</Button>
            <Button size="sm" variant="outline" disabled={dis || !open} icon={<HiOutlineCalendarDays />} onClick={() => setExtend(today())}>Estender validade</Button>
            <span className="mx-1 h-5 w-px bg-slate-300 dark:bg-slate-600" />
            <Button size="sm" variant="outline" disabled={dis || !open} icon={<HiOutlineXMark />} onClick={() => setRejecting(true)}>Recusada pelo cliente</Button>
            <Button size="sm" variant="outline" disabled={dis || !open} icon={<HiOutlineCheck />} onClick={() => run('accept')}>Aceite pelo cliente</Button>
            <Button size="sm" variant="outline" disabled={dis || !open} icon={<HiOutlineNoSymbol />} onClick={() => setConfirm('cancel')}>Cancelar cotação</Button>
            </>}
            {issues && <Button size="sm" variant="success" disabled={dis || !open} icon={<HiOutlineBanknotes />} onClick={() => setConfirm('invoice')}>Converter em Fatura</Button>}
          </SelectionBar>
      </>}>
        <SearchInput value={q} onChange={setQ} placeholder="Nº cotação, cliente ou NUIT…" className="w-64" />
        <Select value={bu} onChange={(e) => setBu(e.target.value)} className="w-48" options={[{ value: '', label: 'Todos os negócios' }, ...buNames.map((b) => ({ value: b, label: b }))]} />
        <Select value={status} onChange={(e) => setStatus(e.target.value)} className="w-44" options={[{ value: '', label: 'Todos os estados' }, ...Q_STATUSES.map(([v, l]) => ({ value: v, label: l }))]} />
        <Select value={period} onChange={(e) => setPeriod(e.target.value)} className="w-44" options={PERIOD_OPTIONS} />
      </FilterBar>
      <DataTable details={quotationDetails} columns={columns} rows={rows} loading={list.isLoading} search={false} onRowClick={setSel} selectedKey={sel?.id ?? null} rowKey={(x) => x.id!} />

      <ReasonDialog open={rejecting} title="Cotação Recusada" label="Motivo da recusa do cliente" loading={op.isPending}
        onClose={() => setRejecting(false)} onConfirm={(r) => run('reject', r)} />
      <ConfirmDialog open={confirm === 'cancel'} title="Confirmar Cancelamento" confirmLabel="Cancelar Cotação" loading={op.isPending}
        message={`Cancelar a cotação ${sel?.quotationNumber}?`} onClose={() => setConfirm(null)} onConfirm={() => run('cancel')} />
      <ConfirmDialog open={confirm === 'convert'} tone="primary" title="Confirmar Conversão" confirmLabel="Converter em Encomenda" loading={op.isPending}
        message={`Converter a cotação ${sel?.quotationNumber} numa encomenda? A encomenda mantém exactamente os preços cotados e fica pendente de aprovação. A cotação não poderá ser convertida outra vez.`}
        onClose={() => setConfirm(null)} onConfirm={() => run('convert')} />
      <ConfirmDialog open={confirm === 'invoice'} tone="success" title="Confirmar Emissão de Fatura" confirmLabel="Emitir Fatura" loading={op.isPending}
        message={`Converter a cotação ${sel?.quotationNumber} directamente numa Fatura comercial (FT)? A fatura mantém exactamente os preços cotados, efectua a baixa de stock e cria a conta a receber. A cotação não poderá ser convertida outra vez.`}
        onClose={() => setConfirm(null)} onConfirm={() => run('invoice')} />
      <Modal open={extend !== null} onClose={() => setExtend(null)} title="Estender Validade" size="sm"
        footer={<><Button variant="outline" onClick={() => setExtend(null)}>Cancelar</Button><Button loading={op.isPending} disabled={!extend} onClick={() => run('extend', extend!)}>Estender</Button></>}>
        <p className="mb-3 text-sm text-muted">Estender volta a garantir ao cliente os preços desta proposta.</p>
        <Input label="Validade actual" value={fmtDate(sel?.validUntil)} readOnly />
        <div className="h-3" />
        <Input label="Nova validade" type="date" value={extend ?? ''} onChange={(e) => setExtend(e.target.value)} />
      </Modal>
      <ChoiceDialog open={printFmt} title={`Imprimir Cotação ${sel?.quotationNumber ?? ''}`} message="Seleccione o formato de impressão da cotação"
        options={['Folha A4 Oficial', 'Talão Térmico (80mm)']} onClose={() => setPrintFmt(false)}
        onChoose={(i) => { setPrintFmt(false); if (sel?.id) void openPdf(i === 1 ? comercialQuotationsApi.renderQuotationThermal(sel.id) : comercialQuotationsApi.renderQuotation(sel.id)); }} />
    </>
  );
}

function QuotationEditor({ lookups, loaded, onClose }: { lookups: CommercialLookups; loaded: QuotationDTO | null; onClose: () => void }) {
  const { clients, products, warehouses } = lookups;
  // A seller saves a new quotation but only views a saved one (the server refuses the change).
  const canChange = useCanChangeRecords();
  const editable = !loaded || (canChange && loaded.status === 'DRAFT');
  const [clientId, setClientId] = useState(loaded?.clientId ? String(loaded.clientId) : '');
  const [walkIn, setWalkIn] = useState(loaded?.walkInName ?? '');
  const [warehouseId, setWarehouseId] = useState(loaded?.warehouseId ? String(loaded.warehouseId) : String(warehouses[0]?.id ?? ''));
  const [validity, setValidity] = useState(() => {
    if (loaded?.quotationDate && loaded.validUntil) {
      const d = Math.round((new Date(loaded.validUntil).getTime() - new Date(loaded.quotationDate).getTime()) / 86400000);
      if (d > 0) return String(d);
    }
    return String(DEFAULT_VALIDITY_DAYS);
  });
  const [paymentTerms, setPaymentTerms] = useState(loaded?.paymentTerms ?? '');
  const [deliveryTerms, setDeliveryTerms] = useState(loaded?.deliveryTerms ?? '');
  const [deliveryDays, setDeliveryDays] = useState(loaded?.deliveryDays != null ? String(loaded.deliveryDays) : '');
  const [notes, setNotes] = useState(loaded?.notes ?? '');
  const [lines, setLines] = useState<DraftLine[]>(() => (loaded?.lines ?? []).map((l) => newLine({
    productId: l.productId ?? null, quantity: String(l.quantity ?? 1), discountPercentage: String(l.discountPercentage ?? 0),
    fixedUnitPrice: l.unitPrice ?? null, taxRate: l.taxRate ?? null,
  })));

  const save = useAction(async () => {
    const err = validateLines(lines, products, 'à cotação');
    if (err) throw new Error(err);
    if (!warehouseId) throw new Error('Seleccione o armazém.');
    const v = Number(validity);
    if (!Number.isInteger(v) || v <= 0) throw new Error('A validade deve ser um número de dias positivo.');
    const dd = deliveryDays.trim() ? Number(deliveryDays) : null;
    if (dd != null && (!Number.isInteger(dd) || dd < 0)) throw new Error('Os dias de entrega devem ser um número inteiro.');
    const reqLines: CreateQuotationLineRequest[] = lines.map((l) => ({ productId: l.productId, quantity: toNum(l.quantity), discountPercentage: toNum(l.discountPercentage) }));
    const common = {
      clientId: effectiveClientId(clients, clientId ? Number(clientId) : null), walkInName: blankToNull(walkIn), warehouseId: Number(warehouseId),
      validityDays: v, paymentTerms: blankToNull(paymentTerms), deliveryTerms: blankToNull(deliveryTerms), deliveryDays: dd, notes: blankToNull(notes), lines: reqLines,
    };
    if (!loaded) {
      const s = await comercialQuotationsApi.createQuotation({ ...common, companyId: activeCompanyId() });
      return `Cotação ${s.quotationNumber} guardada como rascunho; total ${fmtMoney(s.totalAmount)}. Depois de a enviar ao cliente, use "Marcar como enviada".`;
    }
    const s = await comercialQuotationsApi.updateQuotation(loaded.id!, { ...common, version: loaded.version });
    return `Cotação ${s.quotationNumber} actualizada; total ${fmtMoney(s.totalAmount)}.`;
  }, { success: (m) => m, invalidate: [['comercial', 'quotations']], onSuccess: onClose });

  return (
    <div className="space-y-4">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <div className="flex items-center gap-2">
          <Button variant="ghost" icon={<HiOutlineArrowLeft />} onClick={onClose}>Voltar</Button>
          <h2 className="text-lg font-semibold">{!loaded ? 'Nova Cotação' : `${editable ? 'Editar' : 'Consultar'} Cotação ${loaded.quotationNumber}`}</h2>
          {loaded && <StatusBadge status={loaded.status} label={Q_LABEL[loaded.status ?? '']} />}
        </div>
        {editable && <Button loading={save.isPending} onClick={() => save.mutate()}>{loaded ? 'Guardar alterações' : 'Guardar Cotação'}</Button>}
      </div>
      {!editable && <div className="rounded-lg border border-blue-200 bg-blue-50 p-3 text-sm text-blue-800 dark:border-blue-900 dark:bg-blue-950/30 dark:text-blue-200">
        {canChange ? 'Depois do envio, a cotação fica apenas para consulta. Use as operações próprias do estado.'
          : 'O seu perfil só consulta as cotações gravadas. Para as alterar, peça a um Gestor ou Administrador.'}</div>}
      <Card>
        <FormGrid>
          <Select label="Cliente" value={clientId} disabled={!editable} options={clientOptions(clients)} onChange={(e) => setClientId(e.target.value)} />
          <Input label="Comprador (opcional)" value={walkIn} disabled={!editable} onChange={(e) => setWalkIn(e.target.value)} />
          <Select label="Armazém" value={warehouseId} disabled={!editable} placeholder="Seleccionar…" options={warehouses.map((w) => ({ value: String(w.id), label: w.name ?? '' }))} onChange={(e) => setWarehouseId(e.target.value)} />
          <Input label="Validade (dias)" type="number" min={1} value={validity} disabled={!editable} onChange={(e) => setValidity(e.target.value)} />
          <Input label="Condições de pagamento" value={paymentTerms} disabled={!editable} onChange={(e) => setPaymentTerms(e.target.value)} />
          <Input label="Prazo de entrega" value={deliveryTerms} disabled={!editable} onChange={(e) => setDeliveryTerms(e.target.value)} />
          <Input label="Dias" type="number" min={0} value={deliveryDays} disabled={!editable} onChange={(e) => setDeliveryDays(e.target.value)} />
          <Input label="Observações" value={notes} disabled={!editable} onChange={(e) => setNotes(e.target.value)} />
        </FormGrid>
      </Card>
      <LineItemsEditor title="Itens da Cotação" lines={lines} onChange={setLines} products={products} showSerial={false} disabled={!editable} />
    </div>
  );
}
