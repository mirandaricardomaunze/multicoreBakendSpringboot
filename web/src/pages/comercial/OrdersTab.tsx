/**
 * Pedidos & Separação — CommercialOrdersView + CommercialOrderOperations + CommercialOrderActions + CustomerOrderFulfillmentActions.
 */
import { useMemo, useState } from 'react';
import { OwnDocumentsNotice } from '@/components/domain/OwnDocumentsNotice';
import toast from 'react-hot-toast';
import {
  HiOutlineArrowPath, HiOutlineDocumentText, HiOutlinePencil, HiOutlinePrinter, HiOutlineClock, HiOutlineArchiveBox,
  HiOutlineTruck, HiOutlineArrowsRightLeft, HiOutlineNoSymbol, HiOutlineBanknotes, HiOutlinePlus,
} from 'react-icons/hi2';
import { Badge, Button, ConfirmDialog, DataTable, Pager, SearchInput, Select, StatusBadge, type Column, SelectionBar, FilterBar } from '@/components/ui';
import { useAction, useApi } from '@/hooks/api';
import { errorText } from '@/api/http';
import { comercialOrdersApi } from '@/api/modules/comercialOrders';
import { comercialInvoicesApi } from '@/api/modules/comercialInvoices';
import { fmtDate, fmtMoney } from '@/lib/format';
import { statusLabel } from '@/lib/labels';
import type { InvoiceDTO, OrderDTO, OrderKind } from '@/contracts/generated';
import { useCanChangeRecords, useCanIssueSalesDocuments } from '@/hooks/useAccess';
import { ChoiceDialog, openPdf, useIsManager, useSensitivePrint, type CommercialLookups } from './shared';
import { PERIOD_OPTIONS, inPeriod } from '@/lib/period';
import { ORDER_KIND_LABELS, OrderEditor, isAmendableInSeparation, isEditableOrderStatus } from './OrderEditor';
import {
  CancelOrderModal, OrderApprovalModal, OrderDetailsModal, OrderEventsModal, OrderPickingModal, OrderToGuideModal, OrderToTransferModal,
} from './OrderDialogs';

const ORDER_STATUSES = ['PENDING', 'PENDING_APPROVAL', 'AWAITING_SEPARATION', 'IN_SEPARATION', 'SEPARATED', 'GUIDE_PENDING', 'GUIDED',
  'TRANSFER_PENDING', 'TRANSFERRED', 'BILLED', 'CANCELLED'];
const STATUS_TEXT: Record<string, string> = {
  PENDING: 'Pendente', PENDING_APPROVAL: 'Pendente de aprovação', AWAITING_SEPARATION: 'Aguarda separação', IN_SEPARATION: 'Em separação',
  SEPARATED: 'Separado', GUIDE_PENDING: 'Guia por aprovar', GUIDED: 'Expedido por guia', TRANSFER_PENDING: 'Transferência por aprovar',
  TRANSFERRED: 'Transferido', BILLED: 'Faturado', INVOICED: 'Faturado', CANCELLED: 'Cancelado',
};
const kindOf = (o: OrderDTO): OrderKind => o.kind ?? 'FORMAL_ORDER';
const usesSeparation = (k: OrderKind) => k !== 'FORMAL_ORDER';
const PAGE_SIZE = 50;

export default function OrdersTab({ lookups, onInvoiced }: { lookups: CommercialLookups; onInvoiced?: () => void }) {
  const manager = useIsManager();
  const issues = useCanIssueSalesDocuments();
  // A seller places orders but never changes a saved one: the existing order opens read-only (2026-12-26).
  const canChange = useCanChangeRecords();
  const [page, setPage] = useState(0);
  const list = useApi(['comercial', 'orders', 'page', page], () => comercialOrdersApi.getOrdersPage(page, PAGE_SIZE));
  const [q, setQ] = useState('');
  const [bu, setBu] = useState('');
  const [status, setStatus] = useState('');
  const [period, setPeriod] = useState('');
  const [selected, setSelected] = useState<OrderDTO | null>(null);
  const [editor, setEditor] = useState<{ order: OrderDTO | null } | null>(null);
  const [detailsId, setDetailsId] = useState<number | null>(null);
  const [events, setEvents] = useState<OrderDTO | null>(null);
  const [picking, setPicking] = useState<OrderDTO | null>(null);
  const [toGuide, setToGuide] = useState<OrderDTO | null>(null);
  const [toTransfer, setToTransfer] = useState<OrderDTO | null>(null);
  const [approval, setApproval] = useState<OrderDTO | null>(null);
  const [cancelOpen, setCancelOpen] = useState(false);
  const [billConfirm, setBillConfirm] = useState<OrderDTO | null>(null);
  const [guideOffer, setGuideOffer] = useState<{ invoice: InvoiceDTO; orderNumber: string } | null>(null);
  const [printChoice, setPrintChoice] = useState<{ order: OrderDTO; mode: 'billed' | 'picking' } | null>(null);
  const sp = useSensitivePrint();

  const rows = useMemo(() => (list.data?.items ?? []).filter((o) => {
    const buName = o.businessUnitName || '—';
    if (bu && buName !== bu) return false;
    if (status && o.status !== status && !(status === 'BILLED' && o.status === 'INVOICED')) return false;
    if (!inPeriod(o.expectedDeliveryDate, period)) return false;
    const t = q.trim().toLowerCase();
    return !t || [o.orderNumber, o.clientName, o.walkInName].some((v) => (v ?? '').toLowerCase().includes(t));
  }), [list.data, bu, status, period, q]);

  const refresh = () => void list.refetch();
  const requireSelected = (fn: (o: OrderDTO) => void) => () => {
    if (!selected) { toast.error('Seleccione uma encomenda na tabela para continuar.'); return; }
    fn(selected);
  };

  /* Imprimir (CustomerOrderFulfillmentActions.printSelected) */
  const printA4 = (o: OrderDTO) => sp.print('ORDER', o.id!, `Encomenda ${o.orderNumber}`, () => comercialOrdersApi.renderOrder(o.id!), refresh);
  const printOrder = (o: OrderDTO) => {
    if (o.status === 'INVOICED' || o.status === 'BILLED') setPrintChoice({ order: o, mode: 'billed' });
    else if (usesSeparation(kindOf(o)) || o.status === 'AWAITING_SEPARATION' || o.status === 'IN_SEPARATION') setPrintChoice({ order: o, mode: 'picking' });
    else void printA4(o);
  };
  const onPrintChoice = async (i: number) => {
    const c = printChoice!;
    setPrintChoice(null);
    const o = c.order;
    if (c.mode === 'billed') {
      if (i === 0) return void printA4(o);
      try {
        const full = await comercialOrdersApi.getOrderById(o.id!);
        if (full.invoiceId) void sp.print('REMITTANCE_GUIDE', full.invoiceId, `Guia de remessa da encomenda ${o.orderNumber}`, () => comercialInvoicesApi.renderGuide(full.invoiceId!), refresh);
        else void printA4(o);
      } catch (e) { toast.error(errorText(e)); }
      return;
    }
    if (i === 0) void printA4(o);
    else if (i === 1) { await openPdf(comercialOrdersApi.printPicking(o.id!)); refresh(); }
    else { await openPdf(comercialOrdersApi.printPickingA4(o.id!)); refresh(); }
  };

  /* Editar / consultar (CommercialOrderLifecycleCoordinator.openSelected) */
  const openEditor = async (o: OrderDTO) => {
    try {
      const full = await comercialOrdersApi.getOrderById(o.id!);
      if (!canChange) return setDetailsId(full.id!);
      if (isAmendableInSeparation(full.status) && manager) return setEditor({ order: full });
      if (!isEditableOrderStatus(full.status)) {
        toast(`Esta encomenda está em "${full.statusLabel ?? statusLabel(full.status)}". ${isAmendableInSeparation(full.status)
          ? 'Só um gestor ou administrador pode alterar uma encomenda que já está com o armazém.' : 'Já não pode ser alterada.'} Foram abertos os detalhes.`);
        return setDetailsId(full.id!);
      }
      setEditor({ order: full });
    } catch (e) { toast.error(errorText(e)); }
  };

  /* Marcar como separado */
  const separate = (o: OrderDTO) => {
    const why = o.status === 'SEPARATED' ? 'Esta encomenda já está separada. O passo seguinte é "Faturar Encomenda".'
      : o.status === 'INVOICED' || o.status === 'BILLED' ? 'Esta encomenda já foi faturada.'
        : o.status === 'CANCELLED' ? 'Esta encomenda foi cancelada.' : null;
    if (why) return toast(why);
    setPicking(o);
  };

  /* Converter em guia (venda) ou transferência (reposição) */
  const convertGuide = async (o: OrderDTO) => {
    if (kindOf(o) === 'INTERNAL_REPLENISHMENT') return convertTransfer(o);
    if (o.status !== 'PENDING') return toast.error(`A encomenda deve estar pendente e aprovada. Estado actual: ${statusLabel(o.status)}.`);
    try { setToGuide(await comercialOrdersApi.getOrderById(o.id!)); } catch (e) { toast.error(errorText(e)); }
  };
  const convertTransfer = async (o: OrderDTO) => {
    try { setToTransfer(await comercialOrdersApi.getOrderById(o.id!)); } catch (e) { toast.error(errorText(e)); }
  };

  /* Faturar (CommercialOrderActions.billSelectedOrder) */
  // The visible "Faturar Encomenda" only where startBill goes on: billable, or pending approval (it opens the approval first).
  const canBill = (o: OrderDTO) => {
    const s = o.status ?? ''; const k = kindOf(o);
    return k !== 'INTERNAL_REPLENISHMENT' && (s === 'SEPARATED' || s === 'PENDING_APPROVAL' || (s === 'PENDING' && !usesSeparation(k)));
  };
  const startBill = (o: OrderDTO) => {
    const s = o.status ?? '';
    if (s === 'BILLED' || s === 'INVOICED') return toast.error(`A encomenda ${o.orderNumber} já foi faturada anteriormente. Não é permitido faturar a mesma encomenda novamente.`);
    const k = kindOf(o);
    const billable = s === 'SEPARATED' || (s === 'PENDING' && !usesSeparation(k));
    if (!billable) {
      if (s === 'PENDING_APPROVAL') return setApproval(o);
      return toast.error(`Apenas pedidos separados podem ser faturados. Estado actual: ${statusLabel(s)}.`);
    }
    setBillConfirm(o);
  };
  const bill = useAction((o: OrderDTO) => (usesSeparation(kindOf(o)) ? comercialOrdersApi.billFulfillmentOrder(o.id!) : comercialOrdersApi.billOrder(o.id!)), {
    success: (inv) => `Encomenda ${billConfirm?.orderNumber} faturada · fatura ${inv.invoiceNumber}.`,
    invalidate: [['comercial', 'orders'], ['comercial', 'invoices']],
    onSuccess: (inv) => { const n = billConfirm?.orderNumber ?? ''; setBillConfirm(null); onInvoiced?.(); setGuideOffer({ invoice: inv, orderNumber: n }); },
  });

  if (editor) return <OrderEditor lookups={lookups} editing={editor.order} onClose={() => { setEditor(null); refresh(); }} />;

  const sel = selected;
  const kind = sel ? kindOf(sel) : null;
  const columns: Column<OrderDTO>[] = [
    { key: 'orderNumber', header: 'Nº Encomenda' },
    { key: 'client', header: 'Cliente', value: (o) => o.walkInName || o.clientName },
    { key: 'status', header: 'Estado', render: (o) => <StatusBadge status={o.status} />, value: (o) => o.status },
    { key: 'totalAmount', header: 'Total', align: 'right', render: (o) => fmtMoney(o.totalAmount), value: (o) => o.totalAmount },
    { key: 'prints', header: 'Impressões', wideOnly: true, value: (o) => (o.printCount <= 0 ? '—' : o.printedAt ? `${o.printCount} × ${fmtDate(o.printedAt)}` : String(o.printCount)) },
    { key: 'kind', header: 'Tipo', value: (o) => o.kindLabel ?? ORDER_KIND_LABELS[kindOf(o)] },
    { key: 'origin', header: 'Origem', wideOnly: true, value: (o) => o.originLabel ?? o.origin ?? 'Balcão' },
    { key: 'delivery', header: 'Entrega prevista', value: (o) => o.expectedDeliveryDate ?? '',
      render: (o) => (o.expectedDeliveryDate ? <span className={o.deliveryOverdue ? 'text-red-600' : ''}>{fmtDate(o.expectedDeliveryDate)}{o.deliveryOverdue ? ' (em atraso)' : ''}</span> : 'Sem data') },
    { key: 'bu', header: 'Negócio', wideOnly: true, value: (o) => o.businessUnitName || '—' },
  ];

  return (
    <>
      {/* The tab label already names the screen: the title stays for screen readers and its buttons join the filter bar, so the table starts higher (WEB_UI_CONSISTENCY_SPEC §5). */}
      <h2 className="sr-only">{manager ? 'Central de Pedidos e Separação' : 'Central de Pedidos'}</h2>
      <OwnDocumentsNotice />
      <FilterBar className="mb-3" actions={<>
          <Button variant="outline" icon={<HiOutlineArrowPath />} onClick={refresh}>Actualizar</Button>
          <Button variant="success" icon={<HiOutlinePlus />} disabled={lookups.warehouses.length === 0} onClick={() => setEditor({ order: null })}>Novo Pedido de Cliente</Button>
          <SelectionBar inline primary={issues ? <Button size="sm" variant="success" disabled={!sel || !canBill(sel)} icon={<HiOutlineBanknotes />} onClick={requireSelected(startBill)}>Faturar Encomenda</Button> : undefined} label={sel ? <>Seleccionada: <b>{sel.orderNumber}</b> <Badge>{ORDER_KIND_LABELS[kind!]}</Badge></> : 'Seleccione uma encomenda na tabela.'}>
            <Button size="sm" variant="outline" disabled={!sel} icon={<HiOutlineDocumentText />} onClick={requireSelected((o) => setDetailsId(o.id!))}>Ver Ficha Completa</Button>
            <Button size="sm" variant="outline" disabled={!sel} icon={<HiOutlinePencil />} onClick={requireSelected((o) => void openEditor(o))}>{canChange ? 'Editar / Consultar' : 'Consultar'}</Button>
            <Button size="sm" variant="outline" disabled={!sel} icon={<HiOutlinePrinter />} onClick={requireSelected(printOrder)}>Imprimir PDF</Button>
            <Button size="sm" variant="outline" disabled={!sel} icon={<HiOutlineClock />} onClick={requireSelected(setEvents)}>Histórico operacional</Button>
            {issues && <Button size="sm" variant="outline" disabled={!sel || kind === 'INTERNAL_REPLENISHMENT'} icon={<HiOutlineTruck />} onClick={requireSelected((o) => void convertGuide(o))}>Converter em Guia</Button>}
            {manager && <>
              <span className="mx-1 h-5 w-px bg-slate-300 dark:bg-slate-600" />
              {/* Only kinds that go through the warehouse are picked; an A4 order goes straight to invoicing. */}
              {(!kind || usesSeparation(kind)) && <Button size="sm" variant="outline" disabled={!sel} icon={<HiOutlineArchiveBox />} onClick={requireSelected(separate)}>Marcar como separado</Button>}
              <Button size="sm" variant="outline" disabled={!sel || kind !== 'INTERNAL_REPLENISHMENT'} icon={<HiOutlineArrowsRightLeft />} onClick={requireSelected((o) => void convertTransfer(o))}>Converter em Transferência</Button>
              <Button size="sm" variant="outline" icon={<HiOutlineNoSymbol />} onClick={() => setCancelOpen(true)}>Cancelar Encomenda</Button>
            </>}
          </SelectionBar>
      </>}>
        <SearchInput value={q} onChange={setQ} placeholder="Nº encomenda ou cliente…" className="w-64" />
        <Select value={bu} onChange={(e) => setBu(e.target.value)} className="w-48"
          options={[{ value: '', label: 'Todos os negócios' }, { value: '—', label: '—' }, ...lookups.businessUnits.map((b) => ({ value: b.name ?? '', label: b.name ?? '' }))]} />
        <Select value={status} onChange={(e) => setStatus(e.target.value)} className="w-52"
          options={[{ value: '', label: 'Todos os estados' }, ...ORDER_STATUSES.map((s) => ({ value: s, label: STATUS_TEXT[s] }))]} />
        <Select value={period} onChange={(e) => setPeriod(e.target.value)} className="w-44" options={PERIOD_OPTIONS} />
      </FilterBar>
      <DataTable columns={columns} rows={rows} loading={list.isLoading} search={false} pageSize={PAGE_SIZE}
        onRowClick={(o) => setSelected(o)} selectedKey={sel?.id ?? null} rowKey={(o) => o.id!} />
      {list.data && <Pager page={list.data.page} totalPages={list.data.totalPages} totalElements={list.data.totalElements} onChange={(p) => { setPage(p); setSelected(null); }} />}

      <OrderDetailsModal orderId={detailsId} onClose={() => setDetailsId(null)} onPrint={(o) => { setDetailsId(null); printOrder(o); }} />
      <OrderEventsModal order={events} onClose={() => setEvents(null)} />
      <OrderPickingModal order={picking} onClose={() => setPicking(null)} />
      <OrderToGuideModal order={toGuide} onClose={() => setToGuide(null)} />
      <OrderToTransferModal order={toTransfer} onClose={() => setToTransfer(null)} />
      <OrderApprovalModal order={approval} onClose={() => setApproval(null)} />
      <CancelOrderModal open={cancelOpen} preselect={sel} onClose={() => setCancelOpen(false)} />
      <ConfirmDialog open={!!billConfirm} tone="success" title="Faturar Encomenda" confirmLabel="Faturar" loading={bill.isPending}
        message={`Emitir a fatura da encomenda ${billConfirm?.orderNumber} (${fmtMoney(billConfirm?.totalAmount)})?`}
        onClose={() => setBillConfirm(null)} onConfirm={() => billConfirm && bill.mutate(billConfirm)} />
      <GuideOfferDialog offer={guideOffer} onClose={() => setGuideOffer(null)} print={sp.print} />
      <ChoiceDialog open={!!printChoice} onClose={() => setPrintChoice(null)} onChoose={(i) => void onPrintChoice(i)}
        title={printChoice?.mode === 'billed' ? 'Imprimir Documento' : 'Imprimir Guia de Separação'}
        message={printChoice?.mode === 'billed' ? 'A encomenda já se encontra faturada.\nSelecione o documento que pretende emitir:' : 'Seleccione o formato de impressão da guia de separação:'}
        options={printChoice?.mode === 'billed' ? ['Folha de Encomenda (A4)', 'Guia de Remessa / Transporte'] : ['Folha de Encomenda A4', 'Talão Térmico 80mm', 'Folha de Separação A4']} />
      {sp.dialog}
    </>
  );
}

/** Depois de faturar: oferecer a Guia de Remessa / Transporte (REMITTANCE_GUIDE). */
export function GuideOfferDialog({ offer, onClose, print }: {
  offer: { invoice: InvoiceDTO; orderNumber: string } | null; onClose: () => void;
  print: ReturnType<typeof useSensitivePrint>['print'];
}) {
  return (
    <ConfirmDialog open={!!offer} tone="primary" title="Emitir Guia de Transporte" confirmLabel="Emitir Guia" onClose={onClose}
      message={`Encomenda ${offer?.orderNumber} faturada. Fatura: ${offer?.invoice.invoiceNumber} (stock movimentado pelo faturador). Deseja emitir e visualizar a Guia de Remessa / Transporte agora para acompanhar a mercadoria?`}
      onConfirm={() => {
        const inv = offer!.invoice;
        onClose();
        void print('REMITTANCE_GUIDE', inv.id!, `Guia de remessa da fatura ${inv.invoiceNumber}`, () => comercialInvoicesApi.renderGuide(inv.id!));
      }} />
  );
}
