/** Recibos — ReceiptsPanel + ReceiptsViewCoordinator do desktop (lista, filtros e anulação de recibo). */
import { useMemo, useState } from 'react';
import { HiOutlineArrowPath, HiOutlineNoSymbol } from 'react-icons/hi2';
import { Button, DataTable, ReasonDialog, SearchInput, Select, StatusBadge, type Column, FilterBar } from '@/components/ui';
import { useAction, useApi } from '@/hooks/api';
import { comercialInvoicesApi } from '@/api/modules/comercialInvoices';
import { fmtDateTime, fmtMoney } from '@/lib/format';
import type { ReceiptDTO } from '@/contracts/generated';
import { PAYMENT_METHODS, paymentMethodLabel } from './shared';
import { PERIOD_OPTIONS, inPeriod } from '@/lib/period';

export default function ReceiptsTab() {
  const list = useApi(['comercial', 'receipts'], comercialInvoicesApi.getReceiptsByCompany);
  const [q, setQ] = useState('');
  const [bu, setBu] = useState('');
  const [method, setMethod] = useState('');
  const [status, setStatus] = useState('');
  const [period, setPeriod] = useState('');
  const [sel, setSel] = useState<ReceiptDTO | null>(null);
  const [cancelling, setCancelling] = useState(false);
  const buNames = useMemo(() => [...new Set((list.data ?? []).map((r) => r.businessUnitName).filter(Boolean) as string[])].sort(), [list.data]);
  const rows = useMemo(() => (list.data ?? []).filter((r) => {
    if (bu && (r.businessUnitName || '—') !== bu) return false;
    if (method && (r.paymentMethod ?? '').toUpperCase() !== method) return false;
    if (status === 'COMPLETED' && r.status === 'CANCELLED') return false;
    if (status === 'CANCELLED' && r.status !== 'CANCELLED') return false;
    if (!inPeriod(r.receiptDate, period)) return false;
    const t = q.trim().toLowerCase();
    return !t || [r.receiptNumber, r.invoiceNumber, r.clientName].some((v) => (v ?? '').toLowerCase().includes(t));
  }), [list.data, bu, method, status, period, q]);

  const cancel = useAction((reason: string) => comercialInvoicesApi.cancelReceipt(sel!.id!, reason), {
    success: `Recibo ${sel?.receiptNumber} anulado.`, invalidate: [['comercial', 'receipts'], ['comercial', 'invoices']],
    onSuccess: () => { setCancelling(false); setSel(null); },
  });

  const columns: Column<ReceiptDTO>[] = [
    { key: 'receiptNumber', header: 'Nº Recibo' },
    { key: 'bu', header: 'Negócio', value: (r) => r.businessUnitName || '—' },
    { key: 'invoiceNumber', header: 'Fatura' },
    { key: 'clientName', header: 'Cliente' },
    { key: 'amountPaid', header: 'Montante Pago', align: 'right', render: (r) => fmtMoney(r.amountPaid), value: (r) => r.amountPaid },
    { key: 'paymentMethod', header: 'Método Pag.', value: (r) => paymentMethodLabel(r.paymentMethod) },
    { key: 'status', header: 'Estado', value: (r) => r.status, render: (r) => <StatusBadge status={r.status} /> },
    { key: 'receiptDate', header: 'Data', render: (r) => fmtDateTime(r.receiptDate) },
  ];
  return (
    <>
      {/* The tab label already names the screen: the title stays for screen readers and its buttons join the filter bar, so the table starts higher (WEB_UI_CONSISTENCY_SPEC §5). */}
      <h2 className="sr-only">Recibos Emitidos (Liquidações)</h2>
      <FilterBar actions={<>
          <Button variant="outline" icon={<HiOutlineArrowPath />} onClick={() => void list.refetch()}>Actualizar</Button>
          <Button variant="danger" icon={<HiOutlineNoSymbol />} disabled={!sel || sel.status === 'CANCELLED'} onClick={() => setCancelling(true)}>Anular Recibo</Button>
      </>}>
        <SearchInput value={q} onChange={setQ} placeholder="Nº recibo, fatura ou cliente…" className="w-64" />
        <Select value={bu} onChange={(e) => setBu(e.target.value)} className="w-44" options={[{ value: '', label: 'Todos os negócios' }, ...buNames.map((b) => ({ value: b, label: b }))]} />
        <Select value={method} onChange={(e) => setMethod(e.target.value)} className="w-44" options={[{ value: '', label: 'Todos os métodos' }, ...PAYMENT_METHODS]} />
        <Select value={status} onChange={(e) => setStatus(e.target.value)} className="w-40" options={[{ value: '', label: 'Todos os estados' }, { value: 'COMPLETED', label: 'Concluído' }, { value: 'CANCELLED', label: 'Cancelado' }]} />
        <Select value={period} onChange={(e) => setPeriod(e.target.value)} className="w-44" options={PERIOD_OPTIONS} />
      </FilterBar>
      <div className="h-3" />
      <DataTable columns={columns} rows={rows} loading={list.isLoading} search={false} onRowClick={setSel} selectedKey={sel?.id ?? null} rowKey={(r) => r.id!} />
      <ReasonDialog open={cancelling} title={`Anular Recibo ${sel?.receiptNumber ?? ''}`} label="Motivo da anulação" confirmLabel="Anular" loading={cancel.isPending}
        onClose={() => setCancelling(false)} onConfirm={(r) => cancel.mutate(r)} />
    </>
  );
}
