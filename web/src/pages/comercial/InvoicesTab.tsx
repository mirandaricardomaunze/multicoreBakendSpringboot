/**
 * Faturação — CommercialInvoicesView + CommercialInvoiceOperations + CommercialInvoiceDraftActions do desktop
 * (lista paginada no servidor, editor de nova fatura, anulação, liquidação RC, impressão A4/80mm e guia),
 * mais prestações e devolução de venda (OutstandingAccountsOperationsCoordinator).
 */
import { useMemo, useState } from 'react';
import { useCanIssueSalesDocuments } from '@/hooks/useAccess';
import { OwnDocumentsNotice } from '@/components/domain/OwnDocumentsNotice';
import toast from 'react-hot-toast';
import {
  HiOutlineArrowPath, HiOutlinePrinter, HiOutlineTruck, HiOutlineNoSymbol, HiOutlineBanknotes, HiOutlineDocumentPlus,
  HiOutlineDocumentArrowDown, HiOutlineArrowLeft, HiOutlineCalendarDays, HiOutlineArrowUturnLeft, HiOutlineClipboardDocumentCheck,
} from 'react-icons/hi2';
import { Button, Card, DataTable, FormGrid, Input, Pager, ReasonDialog, SearchInput, Select, StatusBadge, type Column, SelectionBar, FilterBar, toastWarning } from '@/components/ui';
import { useAction, useApi } from '@/hooks/api';
import { activeCompanyId, comercialCoreApi } from '@/api/modules/comercialCore';
import { comercialInvoicesApi } from '@/api/modules/comercialInvoices';
import { fmtDateTime, fmtMoney } from '@/lib/format';
import { statusLabel } from '@/lib/labels';
import type { InvoiceDTO } from '@/contracts/generated';
import {
  ChoiceDialog, LineItemsEditor, blankToNull, docRef, clientOptions, draftTotals, effectiveClientId, openPdf,
  toInvoiceLines, useIsManager, useSensitivePrint, validateLines, type CommercialLookups, type DraftLine,
} from './shared';
import { BillOrderModal } from './OrderDialogs';
import { GuideOfferDialog } from './OrdersTab';
import { InstallmentsModal, ReceiptPaymentModal, SalesReturnModal, buyerName, outstandingAmount } from './InvoiceDialogs';
import { PERIOD_OPTIONS, inPeriod } from '@/lib/period';
import { invoiceDetails } from '@/components/domain/documentDetails';

const INV_STATUSES = [['DRAFT', 'Rascunho'], ['PENDING_APPROVAL', 'Pendente de aprovação'], ['PENDING_DISCOUNT_APPROVAL', 'Aprovação de desconto'],
  ['APPROVED', 'Aprovado'], ['PARTIALLY_PAID', 'Parcialmente paga'], ['REJECTED', 'Rejeitado'], ['PAID', 'Paga'], ['CANCELLED', 'Cancelado']];
const PAGE_SIZE = 50;

export default function InvoicesTab({ lookups }: { lookups: CommercialLookups }) {
  const manager = useIsManager();
  const issues = useCanIssueSalesDocuments();
  const [page, setPage] = useState(0);
  const list = useApi(['comercial', 'invoices', 'page', page], () => comercialInvoicesApi.getInvoicePage(page, PAGE_SIZE));
  const ids = (list.data?.items ?? []).map((i) => i.id!).filter(Boolean);
  const prints = useApi(['comercial', 'invoices', 'print-status', ids.join(',')], () => comercialCoreApi.getPrintStatuses('INVOICE', ids), { enabled: ids.length > 0 });
  const [q, setQ] = useState('');
  const [bu, setBu] = useState('');
  const [status, setStatus] = useState('');
  const [period, setPeriod] = useState('');
  const [sel, setSel] = useState<InvoiceDTO | null>(null);
  const [editing, setEditing] = useState(false);
  const [cancelling, setCancelling] = useState(false);
  const [paying, setPaying] = useState<InvoiceDTO | null>(null);
  const [installments, setInstallments] = useState<InvoiceDTO | null>(null);
  const [returning, setReturning] = useState<InvoiceDTO | null>(null);
  const [printFmt, setPrintFmt] = useState(false);
  const [billOpen, setBillOpen] = useState(false);
  const [guideOffer, setGuideOffer] = useState<{ invoice: InvoiceDTO; orderNumber: string } | null>(null);
  const sp = useSensitivePrint();

  const printLabel = (i: InvoiceDTO) => {
    if (prints.isError) return 'Indisponível';
    if (!prints.data) return 'A verificar…';
    const s = prints.data.find((p) => p.documentId === i.id);
    return !s || s.printCount === 0 ? 'Não impressa' : s.printCount === 1 ? '1 via' : `${s.printCount} vias`;
  };
  const rows = useMemo(() => (list.data?.items ?? []).filter((i) => {
    const buName = i.businessUnitName || 'Misto';
    if (bu && buName !== bu) return false;
    if (status && i.status !== status) return false;
    if (!inPeriod(i.createdAt, period)) return false;
    const t = q.trim().toLowerCase();
    return !t || [i.invoiceNumber, buyerName(i), i.clientTaxId].some((v) => (v ?? '').toLowerCase().includes(t));
  }), [list.data, bu, status, period, q]);

  const cancel = useAction((reason: string) => comercialInvoicesApi.cancelInvoice(sel!.id!, reason), {
    success: `Fatura ${sel?.invoiceNumber} anulada.`, invalidate: [['comercial', 'invoices'], ['comercial', 'receipts']],
    onSuccess: () => { setCancelling(false); setSel(null); },
  });
  const need = (fn: (i: InvoiceDTO) => void) => () => (sel ? fn(sel) : toast.error('Seleccione uma fatura na tabela para continuar.'));
  const startPay = (i: InvoiceDTO) => {
    if (i.status !== 'APPROVED' && i.status !== 'PARTIALLY_PAID') return toast.error(`Apenas faturas por cobrar podem receber recibo. Estado actual: ${statusLabel(i.status)}.`);
    setPaying(i);
  };
  const exportTable = () => void openPdf(comercialCoreApi.renderTable({
    title: 'Faturas Emitidas',
    headers: ['Nº Fatura', 'Cliente', 'Data', 'Negócio', 'Estado', 'Total', 'Em Dívida', 'Impressão'],
    rows: rows.map((i) => [i.invoiceNumber ?? '', buyerName(i) ?? '', fmtDateTime(i.createdAt), i.businessUnitName || 'Misto', statusLabel(i.status),
      fmtMoney(i.totalAmount), fmtMoney(outstandingAmount(i)), printLabel(i)]),
  }));

  if (editing) return <InvoiceEditor lookups={lookups} onClose={() => { setEditing(false); void list.refetch(); }} />;

  const columns: Column<InvoiceDTO>[] = [
    { key: 'invoiceNumber', header: 'Nº Fatura' },
    { key: 'buyer', header: 'Cliente', value: (i) => buyerName(i) },
    { key: 'createdAt', header: 'Data', render: (i) => fmtDateTime(i.createdAt) },
    { key: 'bu', header: 'Negócio', value: (i) => i.businessUnitName || 'Misto' },
    { key: 'status', header: 'Estado', value: (i) => i.status, render: (i) => <StatusBadge status={i.status} /> },
    { key: 'totalAmount', header: 'Total', align: 'right', value: (i) => i.totalAmount, render: (i) => fmtMoney(i.totalAmount) },
    { key: 'due', header: 'Em Dívida', align: 'right', value: (i) => outstandingAmount(i), render: (i) => fmtMoney(outstandingAmount(i)) },
    { key: 'print', header: 'Impressão', value: (i) => printLabel(i) },
  ];
  const dis = !sel;
  return (
    <>
      {/* The tab label already names the screen: the title stays for screen readers and its buttons join the filter bar, so the table starts higher (WEB_UI_CONSISTENCY_SPEC §5). */}
      <h2 className="sr-only">Faturas Recentes</h2>
      <OwnDocumentsNotice />
      <FilterBar className="mb-3" actions={<>
          <Button variant="outline" icon={<HiOutlineArrowPath />} onClick={() => void list.refetch()}>Actualizar</Button>
          <Button variant="outline" icon={<HiOutlineDocumentArrowDown />} onClick={exportTable}>Exportar Tabela</Button>
          {issues && <>
            <Button variant="outline" icon={<HiOutlineClipboardDocumentCheck />} onClick={() => setBillOpen(true)}>Faturar Encomenda</Button>
            <Button variant="success" icon={<HiOutlineDocumentPlus />} disabled={lookups.warehouses.length === 0} onClick={() => {
              if (lookups.clients.length === 0) return toast.error('Registe um cliente antes de emitir a fatura.');
              setEditing(true);
            }}>Nova Fatura</Button>
          </>}
          <SelectionBar inline primary={manager ? <Button size="sm" variant="success" disabled={dis || (sel.status !== 'APPROVED' && sel.status !== 'PARTIALLY_PAID')} icon={<HiOutlineBanknotes />} onClick={need(startPay)}>Liquidar (RC)</Button> : undefined} label={sel ? <>Seleccionada: <b>{sel.invoiceNumber}</b></> : 'Seleccione uma fatura na tabela.'}>
            <Button size="sm" variant="outline" disabled={dis} icon={<HiOutlinePrinter />} onClick={() => setPrintFmt(true)}>Imprimir PDF</Button>
            {issues && <Button size="sm" variant="outline" disabled={dis} icon={<HiOutlineTruck />} onClick={need((i) => void sp.print('REMITTANCE_GUIDE', i.id!, `Guia de remessa da fatura ${i.invoiceNumber}`, () => comercialInvoicesApi.renderGuide(i.id!)))}>Imprimir Guia</Button>}
            {manager && <>
              <Button size="sm" variant="outline" disabled={dis} icon={<HiOutlineNoSymbol />} onClick={() => setCancelling(true)}>Anular Fatura</Button>
              <Button size="sm" variant="outline" disabled={dis} icon={<HiOutlineCalendarDays />} onClick={need(setInstallments)}>Prestações</Button>
              <Button size="sm" variant="outline" disabled={dis} icon={<HiOutlineArrowUturnLeft />} onClick={need(setReturning)}>Devolução</Button>
            </>}
          </SelectionBar>
      </>}>
        <SearchInput value={q} onChange={setQ} placeholder="Nº fatura ou cliente…" className="w-64" />
        <Select value={bu} onChange={(e) => setBu(e.target.value)} className="w-48"
          options={[{ value: '', label: 'Todos os negócios' }, { value: 'Misto', label: 'Misto' }, ...lookups.businessUnits.map((b) => ({ value: b.name ?? '', label: b.name ?? '' }))]} />
        <Select value={status} onChange={(e) => setStatus(e.target.value)} className="w-52" options={[{ value: '', label: 'Todos os estados' }, ...INV_STATUSES.map(([v, l]) => ({ value: v, label: l }))]} />
        <Select value={period} onChange={(e) => setPeriod(e.target.value)} className="w-44" options={PERIOD_OPTIONS} />
      </FilterBar>
      <DataTable details={invoiceDetails} columns={columns} rows={rows} loading={list.isLoading} search={false} pageSize={PAGE_SIZE} onRowClick={setSel} selectedKey={sel?.id ?? null} rowKey={(i) => i.id!} />
      {list.data && <Pager page={list.data.page} totalPages={list.data.totalPages} totalElements={list.data.totalElements} onChange={(p) => { setPage(p); setSel(null); }} />}

      <ReasonDialog open={cancelling} title={`Anular Fatura ${sel?.invoiceNumber ?? ''}`} label="Motivo da anulação" confirmLabel="Anular" loading={cancel.isPending}
        onClose={() => setCancelling(false)} onConfirm={(r) => cancel.mutate(r)} />
      <ChoiceDialog open={printFmt} title={`Imprimir Fatura ${sel?.invoiceNumber ?? ''}`} message="Seleccione o formato de impressão da fatura"
        options={['Folha A4 Oficial (4 Vias)', 'Talão Térmico (80mm)']} onClose={() => setPrintFmt(false)}
        onChoose={(i) => {
          setPrintFmt(false);
          if (!sel?.id) return;
          const id = sel.id;
          void sp.print('INVOICE', id, `Fatura ${sel.invoiceNumber}`, () => (i === 1 ? comercialInvoicesApi.renderInvoiceThermal(id) : comercialInvoicesApi.renderInvoice(id)), () => void prints.refetch());
        }} />
      <ReceiptPaymentModal invoice={paying} onClose={() => setPaying(null)} />
      <InstallmentsModal invoice={installments} onClose={() => setInstallments(null)} />
      <SalesReturnModal invoice={returning} warehouses={lookups.warehouses} onClose={() => setReturning(null)} />
      <BillOrderModal open={billOpen} onClose={() => setBillOpen(false)} onBilled={(inv) => setGuideOffer({ invoice: inv, orderNumber: '' })} />
      <GuideOfferDialog offer={guideOffer} onClose={() => setGuideOffer(null)} print={sp.print} />
      {sp.dialog}
    </>
  );
}

/** Editor de nova fatura (CommercialInvoiceDraftActions.saveInvoiceFromEditor). */
function InvoiceEditor({ lookups, onClose }: { lookups: CommercialLookups; onClose: () => void }) {
  const { clients, products, warehouses, businessUnits } = lookups;
  const [clientId, setClientId] = useState('');
  const [customerName, setCustomerName] = useState('');
  const [warehouseId, setWarehouseId] = useState(String(warehouses[0]?.id ?? ''));
  const [businessUnitId, setBusinessUnitId] = useState('');
  const [lines, setLines] = useState<DraftLine[]>([]);

  const save = useAction(async () => {
    const total = draftTotals(lines, products).total;
    const client = clients.find((c) => String(c.id) === clientId);
    if (client) {
      // CustomerCreditValidator.validateCreditPreFlight
      if (client.creditLimit != null && client.creditLimit <= 0) {
        throw new Error(`O cliente '${client.name}' não tem autorização para vendas a crédito (limite de 0,00 MT).`);
      }
      if (client.creditLimit != null && total > client.creditLimit) {
        throw new Error(`Limite de crédito excedido. Limite: ${fmtMoney(client.creditLimit)} | Dívida actual: ${fmtMoney(0)} | Disponível: ${fmtMoney(client.creditLimit)} | Requerido: ${fmtMoney(total)}.`);
      }
    }
    const err = validateLines(lines, products, 'à fatura');
    if (err) throw new Error(err);
    if (!warehouseId) throw new Error('Seleccione o armazém.');
    return comercialInvoicesApi.createInvoice({
      clientId: effectiveClientId(clients, clientId ? Number(clientId) : null), companyId: activeCompanyId(), warehouseId: Number(warehouseId),
      lines: toInvoiceLines(lines, products), dueDate: null, businessUnitId: businessUnitId ? Number(businessUnitId) : null, customerName: blankToNull(customerName),
    });
  }, {
    invalidate: [['comercial', 'invoices']],
    onSuccess: (created) => {
      if (created.status === 'PENDING_DISCOUNT_APPROVAL') {
        toastWarning(`${docRef('Fatura', created.invoiceNumber)} emitida com desconto superior a 10%. Aguarda aprovação (${fmtMoney(created.totalAmount)}).`, 6000);
      } else toast.success(`${docRef('Fatura', created.invoiceNumber)} emitida · ${fmtMoney(created.totalAmount)}.`);
      onClose();
    },
  });

  return (
    <div className="space-y-4">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <div className="flex items-center gap-2">
          <Button variant="ghost" icon={<HiOutlineArrowLeft />} onClick={onClose}>Voltar</Button>
          <h2 className="text-lg font-semibold">Nova Fatura</h2>
        </div>
        <Button variant="success" loading={save.isPending} onClick={() => save.mutate()}>Emitir Fatura</Button>
      </div>
      <Card>
        <FormGrid>
          <Select label="Cliente" value={clientId} options={clientOptions(clients)} onChange={(e) => setClientId(e.target.value)} />
          <Input label="Comprador (se Consumidor Final)" value={customerName} onChange={(e) => setCustomerName(e.target.value)} />
          <Select label="Armazém de Expedição" value={warehouseId} placeholder="Seleccionar…" options={warehouses.map((w) => ({ value: String(w.id), label: w.name ?? '' }))} onChange={(e) => setWarehouseId(e.target.value)} />
          <Select label="Linha de Negócio" value={businessUnitId} onChange={(e) => setBusinessUnitId(e.target.value)}
            options={[{ value: '', label: '— Misto (Sem restrição) —' }, ...businessUnits.map((b) => ({ value: String(b.id), label: `${b.code ?? ''} - ${b.name ?? ''}` }))]} />
        </FormGrid>
      </Card>
      <LineItemsEditor title="Itens da Fatura" lines={lines} onChange={setLines} products={products} />
    </div>
  );
}
