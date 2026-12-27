/**
 * Diálogos de faturas: ReceiptPaymentDialog (Liquidar RC), InvoiceInstallmentsDialog (prestações)
 * e SalesReturnDialog (devolução de venda → nota de crédito) do desktop.
 */
import { useEffect, useState } from 'react';
import { Button, Checkbox, DetailList, Input, Loading, Modal, Select, StatusBadge } from '@/components/ui';
import { useAction, useApi } from '@/hooks/api';
import { useIsAdmin } from '@/hooks/useAccess';
import { comercialCoreApi } from '@/api/modules/comercialCore';
import { comercialInvoicesApi } from '@/api/modules/comercialInvoices';
import { fmtDate, fmtMoney, fmtNumber } from '@/lib/format';
import type { InvoiceDTO, WarehouseDTO } from '@/contracts/generated';
import { docRef, PAYMENT_METHODS, toNum } from './shared';
import { LinesTable } from './OrderDialogs';

/** InvoiceDTO.outstandingAmount() do contrato Java. */
export function outstandingAmount(i: InvoiceDTO): number {
  // A rejected or cancelled invoice is owed by nobody.
  if (i.status === 'REJECTED' || i.status === 'CANCELLED') return 0;
  const r = (i.totalAmount ?? 0) + (i.noteAdjustment ?? 0) - (i.amountPaid ?? 0);
  return r > 0 ? r : 0;
}
/** InvoiceDTO.buyerName() do contrato Java. */
export const buyerName = (i: InvoiceDTO) => (i.customerName && i.customerName.trim() ? i.customerName : i.clientName);

const INV = [['comercial', 'invoices'], ['comercial', 'receipts']];

/* ───────── Registar recebimento (RC) ───────── */
export function ReceiptPaymentModal({ invoice, onClose }: { invoice: InvoiceDTO | null; onClose: () => void }) {
  const accounts = useApi(['comercial', 'treasury-accounts'], comercialCoreApi.treasuryAccounts, { enabled: !!invoice });
  const due = invoice ? outstandingAmount(invoice) : 0;
  const [accountId, setAccountId] = useState('');
  const [method, setMethod] = useState('CASH');
  const [amount, setAmount] = useState('');
  useEffect(() => { if (invoice) { setAmount(String(outstandingAmount(invoice))); setMethod('CASH'); } }, [invoice]);
  useEffect(() => { if (!accountId && accounts.data?.length) setAccountId(String(accounts.data[0].id)); }, [accounts.data, accountId]);
  const pay = useAction(() => comercialInvoicesApi.createReceipt({ invoiceId: invoice!.id, treasuryAccountId: Number(accountId), paymentMethod: method, amountPaid: toNum(amount) }), {
    success: () => {
      const remaining = due - toNum(amount);
      return remaining > 0 ? `Recibo emitido. Continuam por receber ${fmtMoney(remaining)} desta fatura.` : 'Fatura liquidada. Recibo emitido.';
    },
    invalidate: INV, onSuccess: onClose,
  });
  const noAccounts = accounts.data && accounts.data.length === 0;
  return (
    <Modal open={!!invoice} onClose={onClose} title="Registar recebimento" size="sm"
      footer={<><Button variant="outline" onClick={onClose}>Cancelar</Button>
        <Button variant="success" loading={pay.isPending} disabled={!accountId || toNum(amount) <= 0} onClick={() => pay.mutate()}>Receber</Button></>}>
      <p className="mb-3 text-sm text-muted">Recebimento de cliente e emissão de recibo</p>
      <DetailList items={[['Fatura', invoice?.invoiceNumber], ['Total', fmtMoney(due)]]} />
      {noAccounts ? <p className="mt-3 text-sm text-amber-600">Sem contas de tesouraria. Registe uma conta antes de emitir o recibo.</p> : (
        <div className="mt-3 form-flow">
          <Select label="Conta de tesouraria" value={accountId} onChange={(e) => setAccountId(e.target.value)}
            options={(accounts.data ?? []).map((a) => ({ value: String(a.id), label: `${a.name ?? ''}${a.accountNumber ? ` (${a.accountNumber})` : ''}` }))} />
          <Select label="Método de pagamento" value={method} onChange={(e) => setMethod(e.target.value)} options={PAYMENT_METHODS} />
          <Input label="Valor recebido (MT)" type="number" min={0} step="0.01" value={amount} onChange={(e) => setAmount(e.target.value)} />
        </div>
      )}
    </Modal>
  );
}

/* ───────── Prestações ───────── */
export function InstallmentsModal({ invoice, onClose }: { invoice: InvoiceDTO | null; onClose: () => void }) {
  const list = useApi(['comercial', 'invoices', 'installments', invoice?.id], () => comercialInvoicesApi.getInvoiceInstallments(invoice!.id!), { enabled: !!invoice });
  const accounts = useApi(['comercial', 'treasury-accounts'], comercialCoreApi.treasuryAccounts, { enabled: !!invoice });
  const [parts, setParts] = useState('3');
  const [days, setDays] = useState('30');
  const [payAmount, setPayAmount] = useState('');
  const [accountId, setAccountId] = useState('');
  const [paying, setPaying] = useState(false);
  useEffect(() => { if (!accountId && accounts.data?.length) setAccountId(String(accounts.data[0].id)); }, [accounts.data, accountId]);

  const plan = useAction(() => {
    const d = Math.max(1, Number(days) || 30);
    const first = new Date(Date.now() + d * 86400000);
    const firstDueDate = new Date(first.getTime() - first.getTimezoneOffset() * 60000).toISOString().slice(0, 10);
    return comercialInvoicesApi.createInvoiceInstallmentPlan(invoice!.id!, {
      invoiceId: invoice!.id, numberOfInstallments: Math.max(1, Number(parts) || 1), intervalDays: d, firstDueDate, customAmounts: [],
    });
  }, { success: `Plano de ${parts} prestações criado com sucesso.`, invalidate: [['comercial', 'invoices']] });
  const pay = useAction(() => comercialInvoicesApi.payInvoiceInstallment(invoice!.id!, toNum(payAmount), Number(accountId)), {
    success: 'Recibo emitido; prestações actualizadas.', invalidate: INV, onSuccess: () => { setPaying(false); setPayAmount(''); },
  });
  const balance = invoice ? outstandingAmount(invoice) : 0;
  return (
    <Modal open={!!invoice} onClose={onClose} size="lg" title={`Plano de Prestações — Fatura ${invoice?.invoiceNumber ?? ''}`} footer={<Button onClick={onClose}>Fechar</Button>}>
      <DetailList items={[['Cliente', invoice ? buyerName(invoice) : ''], ['Total da fatura', fmtMoney(invoice?.totalAmount)], ['Saldo devedor', fmtMoney(balance)]]} />
      <div className="my-4 flex flex-wrap items-end gap-2">
        <Input label="Número de Prestações" type="number" min={1} max={60} value={parts} onChange={(e) => setParts(e.target.value)} containerClassName="w-40" />
        <Input label="Intervalo (Dias)" type="number" min={1} max={365} value={days} onChange={(e) => setDays(e.target.value)} containerClassName="w-40" />
        <Button loading={plan.isPending} onClick={() => plan.mutate()}>Estruturar Plano</Button>
        <Button variant="success" className="ml-auto" onClick={() => setPaying(true)}>Amortizar Parcela</Button>
      </div>
      {list.isLoading ? <Loading /> : (
        <LinesTable headers={['Parcela', 'Vencimento', 'Valor da Parcela', 'Liquidado', 'Saldo Restante', 'Estado']}
          rows={(list.data ?? []).map((i) => [`${i.installmentNumber}/${i.totalInstallments}`, fmtDate(i.dueDate), fmtMoney(i.amount), fmtMoney(i.paidAmount), fmtMoney(i.remainingBalance), <StatusBadge status={i.status} />])} />
      )}
      <Modal open={paying} onClose={() => setPaying(false)} title="Amortização de Prestação" size="sm"
        footer={<><Button variant="outline" onClick={() => setPaying(false)}>Cancelar</Button>
          <Button variant="success" loading={pay.isPending} disabled={toNum(payAmount) <= 0 || !accountId} onClick={() => pay.mutate()}>Receber</Button></>}>
        <p className="mb-3 text-sm text-muted">O valor entra por recibo (RC) na conta escolhida.</p>
        <div className="form-flow">
          <Input label="Valor (MT)" type="number" min={0} step="0.01" required value={payAmount} onChange={(e) => setPayAmount(e.target.value)} />
          <Select label="Conta de tesouraria" value={accountId} onChange={(e) => setAccountId(e.target.value)}
            options={(accounts.data ?? []).map((a) => ({ value: String(a.id), label: a.name ?? '' }))} />
        </div>
      </Modal>
    </Modal>
  );
}

/* ───────── Devolução de venda ───────── */
const RETURN_REASONS = [
  { value: 'RETURN', label: 'Devolução de Artigo (RETURN)' }, { value: 'DEFECT', label: 'Defeito / Avaria (DEFECT)' },
  { value: 'COMMERCIAL_DISCOUNT', label: 'Acordo Comercial (COMMERCIAL_DISCOUNT)' },
];
/** Devolução de venda → nota de crédito. O backend exige o armazém onde a mercadoria reentra (SalesReturnWizardRequest.warehouseId). */
export function SalesReturnModal({ invoice, warehouses, onClose }: { invoice: InvoiceDTO | null; warehouses: WarehouseDTO[]; onClose: () => void }) {
  // A manager's credit note waits for another manager or an administrator (PERMISSOES_PROFISSIONAIS_SPEC §3.5).
  const admin = useIsAdmin();
  const lines = useApi(['comercial', 'invoices', 'returnable', invoice?.id], () => comercialInvoicesApi.getReturnableInvoiceLines(invoice!.id!), { enabled: !!invoice });
  const [qty, setQty] = useState<Record<number, string>>({});
  const [restock, setRestock] = useState<Record<number, boolean>>({});
  const [reason, setReason] = useState('RETURN');
  const [desc, setDesc] = useState('');
  const [autoApprove, setAutoApprove] = useState(admin);
  const [warehouseId, setWarehouseId] = useState('');
  useEffect(() => { setQty({}); setRestock({}); setReason('RETURN'); setDesc(''); setAutoApprove(admin); }, [invoice?.id, admin]);
  useEffect(() => { if (!warehouseId && warehouses.length) setWarehouseId(String(warehouses[0].id)); }, [warehouses, warehouseId]);

  const submit = useAction(() => {
    const req = (lines.data ?? []).filter((l) => toNum(qty[l.invoiceLineId!]) > 0)
      .map((l) => ({ invoiceLineId: l.invoiceLineId, quantity: toNum(qty[l.invoiceLineId!]), restock: restock[l.invoiceLineId!] ?? true }));
    if (req.length === 0) throw new Error('Indique a quantidade a devolver em pelo menos uma linha.');
    if (!warehouseId) throw new Error('Seleccione o armazém de entrada da mercadoria devolvida.');
    const over = (lines.data ?? []).find((l) => toNum(qty[l.invoiceLineId!]) > (l.returnableQuantity ?? 0));
    if (over) throw new Error(`A quantidade a devolver de ${over.productName} excede o disponível (${fmtNumber(over.returnableQuantity)}).`);
    return comercialInvoicesApi.processSalesReturn(invoice!.id!, {
      invoiceId: invoice!.id, reason, warehouseId: Number(warehouseId), autoApprove: admin && autoApprove, description: desc.trim(), lines: req,
    });
  }, {
    success: (r) => r.message ?? `${docRef('Nota de crédito', r.creditNoteNumber)} emitida (${fmtMoney(r.totalCredited)}).`,
    invalidate: [['comercial', 'invoices'], ['comercial', 'credit-notes']], onSuccess: onClose,
  });
  return (
    <Modal open={!!invoice} onClose={onClose} size="xl" title={`Devolução de Venda — Fatura ${invoice?.invoiceNumber ?? ''}`}
      footer={<><Button variant="outline" onClick={onClose}>Cancelar</Button><Button variant="danger" loading={submit.isPending} onClick={() => submit.mutate()}>Processar Devolução</Button></>}>
      <DetailList items={[['Fatura Original', invoice?.invoiceNumber], ['Cliente', invoice ? buyerName(invoice) ?? 'Consumidor Final' : ''],
        ['Total Fatura', fmtMoney(invoice?.totalAmount)], ['Saldo Devedor', fmtMoney(invoice ? outstandingAmount(invoice) : 0)]]} />
      <div className="my-3">
        {lines.isLoading ? <Loading /> : (
          <LinesTable headers={['Produto', 'SKU', 'Preço Unit.', 'Faturado', 'Já Devolvido', 'Disponível', 'Cx.', 'Qtd a Devolver', 'Reintegrar Stock?']}
            rows={(lines.data ?? []).map((l) => [l.productName, l.productCode, fmtMoney(l.unitPrice), fmtNumber(l.invoicedQuantity), fmtNumber(l.alreadyReturnedQuantity),
              fmtNumber(l.returnableQuantity), fmtNumber(l.boxes),
              <Input key="q" type="number" min={0} max={l.returnableQuantity ?? undefined} step="any" className="w-24" disabled={(l.returnableQuantity ?? 0) <= 0}
                value={qty[l.invoiceLineId!] ?? ''} onChange={(e) => setQty({ ...qty, [l.invoiceLineId!]: e.target.value })} />,
              <input key="r" type="checkbox" className="h-4 w-4" checked={restock[l.invoiceLineId!] ?? true} onChange={(e) => setRestock({ ...restock, [l.invoiceLineId!]: e.target.checked })} />])} />
        )}
      </div>
      <div className="form-flow">
        <Select label="Armazém de entrada" required value={warehouseId} onChange={(e) => setWarehouseId(e.target.value)} placeholder="Seleccione…"
          options={warehouses.map((w) => ({ value: String(w.id), label: w.name ?? '' }))} />
        <Select label="Motivo" value={reason} onChange={(e) => setReason(e.target.value)} options={RETURN_REASONS} />
        <Input label="Observações" value={desc} onChange={(e) => setDesc(e.target.value)} />
      </div>
      <div className="mt-3"><Checkbox label="Aprovação Imediata da Nota de Crédito" checked={admin && autoApprove} disabled={!admin} onChange={setAutoApprove} /></div>
    </Modal>
  );
}
