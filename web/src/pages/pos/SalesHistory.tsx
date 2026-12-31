/**
 * Histórico de vendas POS e devoluções — equivalente a PosSalesHistoryPanel, PosReturnDialog,
 * PosReturnCoordinator e PosVoucherResultDialog do desktop.
 */
import { useEffect, useMemo, useState } from 'react';
import { OwnDocumentsNotice } from '@/components/domain/OwnDocumentsNotice';
import toast from 'react-hot-toast';
import { HiArrowPath, HiArrowUturnLeft, HiOutlineClipboard, HiOutlinePrinter } from 'react-icons/hi2';
import { Button, DataTable, Input, KpiCard, Modal, Pager, Select, StatusBadge, type Column } from '@/components/ui';
import { useApi } from '@/hooks/api';
import { useCanChangeRecords } from '@/hooks/useAccess';
import { errorText } from '@/api/http';
import { posApi } from '@/api/modules/pos';
import type { InvoiceDTO, StoreVoucherDTO, PosPaymentAccountDTO, WarehouseDTO } from '@/contracts/generated';
import { fmtDate, fmtDateTime, fmtMoney } from '@/lib/format';
import { cn } from '@/lib/cn';
import { fmtQty, parseDecimal, uuid } from './cart';
import { PERIOD_OPTIONS, periodRange } from '@/lib/period';
import { useSensitivePrint } from './SensitivePrint';

const PAGE_SIZE = 50;
const buyerName = (i: InvoiceDTO) => (i.customerName?.trim() ? i.customerName : i.clientName?.trim() ? i.clientName : '—');
const fmtVariation = (v: number | null | undefined) => (v == null ? '—' : `${v > 0 ? '+' : ''}${v.toFixed(1).replace('.', ',')}%`);

export function SalesHistory({ companyId, operator, warehouses, accounts }: {
  companyId: number; operator: string; warehouses: WarehouseDTO[]; accounts: PosPaymentAccountDTO[];
}) {
  const [period, setPeriod] = useState('');
  const [page, setPage] = useState(0);
  const [selected, setSelected] = useState<InvoiceDTO | null>(null);
  const [returning, setReturning] = useState<InvoiceDTO | null>(null);
  const canChange = useCanChangeRecords();
  const { print, dialog } = useSensitivePrint();
  const range = periodRange(period);

  const sales = useApi(['pos', 'sales', period, page], async () => {
    const res = await posApi.getPOSSalesPage(companyId, page, PAGE_SIZE, range.from, range.to);
    const ids = (res.items ?? []).map((i) => i.id).filter((x): x is number => x != null);
    const payments = ids.length ? await posApi.getSalePaymentSummaries(ids).catch(() => []) : [];
    return { ...res, payments: new Map((payments ?? []).map((p) => [p.invoiceId, p])) };
  });
  const summary = useApi(['pos', 'sales-summary', period], () => posApi.getPOSSalesSummary(companyId, range.from, range.to));
  const rows = sales.data?.items ?? [];
  const pageTotal = rows.reduce((s, i) => s + Number(i.totalAmount ?? 0), 0);

  const columns = useMemo<Column<InvoiceDTO>[]>(() => [
    { key: 'invoiceNumber', header: 'Nº Venda' },
    { key: 'createdAt', header: 'Data', render: (i) => fmtDateTime(i.createdAt) },
    { key: 'createdBy', header: 'Operador', render: (i) => i.createdBy ?? '—' },
    { key: 'buyer', header: 'Cliente', value: buyerName, render: buyerName },
    { key: 'totalAmount', header: 'Total', align: 'right', render: (i) => fmtMoney(i.totalAmount) },
    { key: 'tendered', header: 'Entregue', align: 'right', render: (i) => { const p = sales.data?.payments.get(i.id); return p?.tenderedAmount != null ? fmtMoney(p.tenderedAmount) : '—'; } },
    { key: 'change', header: 'Troco', align: 'right', render: (i) => { const p = sales.data?.payments.get(i.id); return p?.changeGiven != null ? fmtMoney(p.changeGiven) : '—'; } },
    { key: 'status', header: 'Estado', render: (i) => <StatusBadge status={i.status} /> },
    { key: 'businessUnitName', header: 'Negócio', render: (i) => i.businessUnitName || '—' },
  ], [sales.data]);

  const reprint = () => {
    if (!selected?.id) return toast.error('Seleccione uma venda na tabela para reimprimir o recibo.');
    const id = selected.id;
    print('RECEIPT', id, `Recibo da venda ${selected.invoiceNumber ?? id}`, () => posApi.renderReceipt(id));
  };
  const startReturn = () => {
    if (!selected) return toast.error('Seleccione a venda a devolver ou trocar.');
    setReturning(selected);
  };

  const s = summary.data;
  return (
    <div>
      <OwnDocumentsNotice />
      <div className="mb-4 grid grid-cols-2 gap-3 xl:grid-cols-4">
        <KpiCard label="Vendas no Período" value={String(s?.count ?? 0)} hint={s?.previousCount != null ? `Período anterior: ${s.previousCount}` : undefined} tone="blue" />
        <KpiCard label="Total POS" value={fmtMoney(s?.totalAmount ?? 0)} tone="green" />
        <KpiCard label="Variação" value={fmtVariation(s?.totalVariationPercent)} hint="Face ao período anterior" tone="amber" />
        <KpiCard label="Total da Página" value={fmtMoney(pageTotal)} hint={`${rows.length} vendas nesta página`} tone="slate" />
      </div>
      <DataTable columns={columns} rows={rows} loading={sales.isLoading} rowKey={(i) => i.id ?? 0} dense pageSize={PAGE_SIZE}
        selectedKey={selected?.id ?? null} onRowClick={setSelected} searchPlaceholder="Filtrar por nº, cliente, operador…"
        toolbar={(
          <div className="flex flex-wrap items-center gap-2">
            <Select value={period} onChange={(e) => { setPeriod(e.target.value); setPage(0); }} options={PERIOD_OPTIONS} />
            <Button variant="ghost" icon={<HiArrowPath />} loading={sales.isFetching} onClick={() => { sales.refetch(); summary.refetch(); }}>Actualizar</Button>
            <Button variant="outline" icon={<HiOutlinePrinter />} onClick={reprint}>Reimprimir Recibo</Button>
            {canChange && <Button variant="secondary" icon={<HiArrowUturnLeft />} onClick={startReturn}>Devolver / Trocar</Button>}
          </div>
        )} />
      <Pager page={page} totalPages={sales.data?.totalPages ?? 0} totalElements={sales.data?.totalElements} onChange={setPage} />
      <ReturnDialog invoice={returning} onClose={() => setReturning(null)} companyId={companyId} operator={operator}
        warehouses={warehouses} accounts={accounts} onDone={() => { sales.refetch(); summary.refetch(); }} />
      {dialog}
    </div>
  );
}

/* ───────────────────────── Devolução ───────────────────────── */

const REFUND_METHODS = [
  { value: 'STORE_CREDIT', label: 'Vale de compras (Store Credit)' }, { value: 'CASH', label: 'Numerário (gaveta da caixa)' }, { value: 'CARD', label: 'Cartão (POS bancário)' },
  { value: 'BANK_TRANSFER', label: 'Transferência bancária' }, { value: 'MPESA', label: 'M-Pesa' }, { value: 'EMOLA', label: 'e-Mola' },
  { value: 'CREDIT', label: 'Crédito em conta corrente' },
];
const NEEDS_ACCOUNT = new Set(['CARD', 'BANK_TRANSFER', 'MPESA', 'EMOLA']);

export function ReturnDialog({ invoice, onClose, companyId, operator, warehouses, accounts, onDone }: {
  invoice: InvoiceDTO | null; onClose: () => void; companyId: number; operator: string;
  warehouses: WarehouseDTO[]; accounts: PosPaymentAccountDTO[]; onDone: () => void;
}) {
  const [qty, setQty] = useState<Record<number, string>>({});
  const [warehouseId, setWarehouseId] = useState('');
  const [method, setMethod] = useState('STORE_CREDIT');
  const [accountId, setAccountId] = useState('');
  const [reason, setReason] = useState('Devolução de cliente');
  const [busy, setBusy] = useState(false);
  const [voucher, setVoucher] = useState<StoreVoucherDTO | null>(null);
  const [idemKey, setIdemKey] = useState('');
  const lines = invoice?.lines ?? [];

  useEffect(() => {
    if (invoice) {
      setQty({}); setMethod('STORE_CREDIT'); setAccountId(''); setReason('Devolução de cliente'); setIdemKey(`RETURN-${uuid()}`);
      setWarehouseId(warehouses[0]?.id != null ? String(warehouses[0].id) : '');
    }
  }, [invoice, warehouses]);

  const parsed = lines.map((l) => {
    const v = parseDecimal(qty[l.id ?? 0] ?? '');
    return { line: l, q: Number.isNaN(v) ? 0 : v };
  });
  const refundTotal = parsed.reduce((s, p) => {
    const lq = Number(p.line.quantity ?? 0);
    return s + (lq > 0 ? (Number(p.line.lineTotal ?? 0) / lq) * p.q : 0);
  }, 0);

  async function submit() {
    if (!invoice?.id) return;
    const chosen = parsed.filter((p) => p.q > 0);
    if (!chosen.length) return toast.error('Indique a quantidade a devolver em pelo menos uma linha.');
    const over = chosen.find((p) => p.q > Number(p.line.quantity ?? 0));
    if (over) return toast.error(`A quantidade a devolver de «${over.line.productName}» excede a quantidade vendida.`);
    if (!warehouseId) return toast.error('Seleccione o armazém de entrada da mercadoria devolvida.');
    if (NEEDS_ACCOUNT.has(method) && !accountId) return toast.error('Seleccione a conta de onde sai o reembolso.');
    if (!reason.trim()) return toast.error('Indique o motivo da devolução.');
    setBusy(true);
    try {
      const res = await posApi.returnSale({
        operator, companyId, invoiceId: invoice.id, warehouseId: Number(warehouseId), reason: reason.trim(), refundMethod: method,
        treasuryAccountId: NEEDS_ACCOUNT.has(method) ? Number(accountId) : null,
        lines: chosen.map((p) => ({ invoiceLineId: p.line.id, quantity: p.q })), idempotencyKey: idemKey,
      });
      toast.success(res.message || `Devolução registada · Nota de crédito ${res.creditNote?.noteNumber ?? ''} · ${fmtMoney(res.creditNote?.totalAmount ?? 0)}`);
      onDone();
      onClose();
      if (res.voucher) setVoucher(res.voucher);
    } catch (e) {
      toast.error(`Não foi possível registar a devolução: ${errorText(e)}`);
    } finally {
      setBusy(false);
    }
  }

  return (
    <>
      <Modal open={!!invoice} onClose={onClose} size="xl" title={`Devolução / Troca — ${invoice?.invoiceNumber ?? ''}`}
        footer={<><Button variant="outline" onClick={onClose}>Cancelar</Button>
          <Button variant="primary" icon={<HiArrowUturnLeft />} loading={busy} onClick={submit}>Confirmar Devolução</Button></>}>
        <p className="mb-3 text-sm text-muted">Cliente: {invoice ? buyerName(invoice) : '—'} · Data: {fmtDate(invoice?.createdAt)} · Total: {fmtMoney(invoice?.totalAmount)}</p>
        <div className="mb-4 overflow-x-auto rounded-lg border border-hairline">
          <table className="w-full text-sm">
            <thead className="bg-thead text-xs uppercase text-muted">
              <tr><th className="px-3 py-2 text-left">Artigo</th><th className="px-3 py-2 text-right">Vendido</th><th className="px-3 py-2 text-right">Preço</th><th className="px-3 py-2 text-right">Total</th><th className="w-36 px-3 py-2 text-right">A devolver</th></tr>
            </thead>
            <tbody>
              {lines.map((l) => (
                <tr key={l.id} className="border-t border-hairline">
                  <td className="px-3 py-2">{l.productName}</td>
                  <td className="px-3 py-2 text-right">{fmtQty(Number(l.quantity ?? 0))}</td>
                  <td className="px-3 py-2 text-right">{fmtMoney(l.unitPrice)}</td>
                  <td className="px-3 py-2 text-right">{fmtMoney(l.lineTotal)}</td>
                  <td className="px-3 py-1.5 text-right">
                    <div className="flex items-center justify-end gap-1">
                      <input inputMode="decimal" placeholder="0" value={qty[l.id ?? 0] ?? ''} onChange={(e) => setQty({ ...qty, [l.id ?? 0]: e.target.value })}
                        className="h-9 w-20 rounded-md border border-slate-300 bg-surface text-center dark:border-slate-600" />
                      <Button size="xs" variant="ghost" onClick={() => setQty({ ...qty, [l.id ?? 0]: String(l.quantity ?? 0) })}>Tudo</Button>
                    </div>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
        <div className="form-flow">
          <Select label="Armazém de entrada" value={warehouseId} onChange={(e) => setWarehouseId(e.target.value)} placeholder="Seleccione…"
            options={warehouses.map((w) => ({ value: w.id ?? '', label: w.name ?? '' }))} />
          <Select label="Forma de reembolso" value={method} onChange={(e) => setMethod(e.target.value)} options={REFUND_METHODS} />
          {NEEDS_ACCOUNT.has(method) && (
            <Select label="Conta de reembolso" value={accountId} onChange={(e) => setAccountId(e.target.value)} placeholder="Seleccione a conta…"
              options={accounts.map((a) => ({ value: a.id ?? '', label: a.name ?? '' }))} />
          )}
          <Input label="Motivo" value={reason} onChange={(e) => setReason(e.target.value)} />
        </div>
        <div className="mt-4 flex flex-wrap items-center justify-between gap-x-3 gap-y-2 rounded-xl bg-thead px-4 py-3">
          <span className="text-sm text-muted">Valor estimado a devolver (com IVA)</span>
          <span className="text-2xl font-bold">{fmtMoney(Math.round(refundTotal * 100) / 100)}</span>
        </div>
      </Modal>
      <VoucherResultDialog voucher={voucher} onClose={() => setVoucher(null)} />
    </>
  );
}

function VoucherResultDialog({ voucher, onClose }: { voucher: StoreVoucherDTO | null; onClose: () => void }) {
  const { print, dialog } = useSensitivePrint();
  const copy = async () => {
    try {
      await navigator.clipboard.writeText(voucher?.code ?? '');
      toast.success('Código do vale copiado.');
    } catch {
      toast.error('Não foi possível copiar o código.');
    }
  };
  return (
    <>
      <Modal open={!!voucher} onClose={onClose} size="sm" title="Vale de Compras Emitido"
        footer={<><Button variant="outline" onClick={onClose}>Fechar</Button>
          <Button icon={<HiOutlinePrinter />} onClick={() => voucher?.id && print('STORE_VOUCHER', voucher.id, `Vale ${voucher.code}`, () => posApi.renderVoucher(voucher.id!))}>Imprimir Vale</Button></>}>
        <div className="space-y-3 text-center">
          <p className="text-sm text-muted">Entregue este código ao cliente. Pode ser usado como forma de pagamento no POS.</p>
          <div className={cn('rounded-xl border-2 border-dashed border-brand-500 px-4 py-5 font-mono text-2xl font-bold tracking-wider')}>{voucher?.code}</div>
          <div className="text-lg font-semibold">{fmtMoney(voucher?.remainingAmount ?? voucher?.initialAmount ?? 0)}</div>
          {voucher?.expiresAt && <div className="text-sm text-muted">Válido até {fmtDate(voucher.expiresAt)}</div>}
          <Button variant="ghost" icon={<HiOutlineClipboard />} onClick={copy}>Copiar código</Button>
        </div>
      </Modal>
      {dialog}
    </>
  );
}
