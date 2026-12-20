/**
 * Adiantamentos — equivalente web de gui/sector/AdvancesPanel.java (módulo "adiantamentos" de SectorModules).
 * "Receber Sinal" emite a fatura de adiantamento (com IVA) e o recibo; "Aplicar na Fatura" desconta o sinal na
 * fatura final com nota de crédito e recibo de compensação; "Devolver Sinal" (gestão) anula com nota de crédito.
 */
import { useMemo, useState } from 'react';
import toast from 'react-hot-toast';
import {
  HiOutlineWallet, HiOutlineHandRaised, HiOutlineLink, HiOutlinePrinter, HiArrowUturnLeft, HiArrowPath,
  HiOutlineClock, HiOutlineCircleStack, HiOutlineCheckBadge,
} from 'react-icons/hi2';
import {
  Badge, Button, ConfirmDialog, DataTable, ErrorState, Input, KpiCard, KpiGrid, Loading, Modal, PageHeader, Select, type Column, type Tone, ActionMenu } from '@/components/ui';
import { useAction, useApi } from '@/hooks/api';
import { errorText, openBlob } from '@/api/http';
import { sectorAdvancesApi } from '@/api/modules/sectorAdvances';
import { companyId, requestKey, sectorLookups } from '@/api/modules/sectorLookups';
import { EntitySelect, datePart, monthStart, parseNum, sum, useClients, useSalesWarehouses, useTreasuryAccounts } from '@/components/sector/shared';
import { fmtDate, fmtMoney } from '@/lib/format';
import type { CustomerAdvanceDTO, CustomerAdvanceStatus, InvoiceDTO, ReceiveAdvanceRequest } from '@/contracts/generated';

const KEY = ['sector', 'advances'];

const STATUS: Record<CustomerAdvanceStatus, { label: string; tone: Tone }> = {
  OPEN: { label: 'Em aberto', tone: 'amber' },
  APPLIED: { label: 'Aplicado', tone: 'green' },
  REFUNDED: { label: 'Devolvido', tone: 'slate' },
};
const statusOf = (s: CustomerAdvanceStatus | null | undefined) => STATUS[s ?? 'OPEN'] ?? STATUS.OPEN;

/** PaymentMethods.Method do desktop, na mesma ordem do diálogo "Receber Sinal". */
const METHODS = [
  { value: 'CASH', label: 'Numerário' },
  { value: 'MPESA', label: 'M-Pesa' },
  { value: 'EMOLA', label: 'E-Mola' },
  { value: 'CARD', label: 'Cartão' },
  { value: 'BANK_TRANSFER', label: 'Transferência' },
];

/** Igual a InvoiceDTO.outstandingAmount() do contrato Java. */
const outstandingAmount = (i: InvoiceDTO) => Math.max(0, Number(i.totalAmount ?? 0) + Number(i.noteAdjustment ?? 0) - Number(i.amountPaid ?? 0));

function printAdvance(a: CustomerAdvanceDTO) {
  // Fatura do sinal e depois o recibo, para o cliente levar os dois documentos.
  if (a.advanceInvoiceId) openBlob(sectorLookups.renderInvoice(a.advanceInvoiceId)).catch((e) => toast.error(`Não foi possível gerar o PDF: ${errorText(e)}`));
  if (a.receiptId) openBlob(sectorAdvancesApi.receiptPdf(a.receiptId)).catch((e) => toast.error(`Não foi possível gerar o recibo: ${errorText(e)}`));
}

export default function AdiantamentosPage() {
  const list = useApi([...KEY, 'list'], sectorAdvancesApi.list);
  const [state, setState] = useState<string>('OPEN');
  const [selectedId, setSelectedId] = useState<number | null>(null);
  const [dialog, setDialog] = useState<'receive' | 'apply' | 'refund' | null>(null);
  const [printAsk, setPrintAsk] = useState<CustomerAdvanceDTO | null>(null);

  const all = useMemo(() => list.data ?? [], [list.data]);
  const rows = useMemo(() => all.filter((a) => !state || (a.status ?? 'OPEN') === state), [all, state]);
  const selected = all.find((a) => a.id === selectedId) ?? null;
  const isOpen = selected?.status === 'OPEN';

  const open = all.filter((a) => a.status === 'OPEN');
  const ms = monthStart();

  const columns: Column<CustomerAdvanceDTO>[] = [
    { key: 'createdAt', header: 'Data', render: (a) => fmtDate(datePart(a.createdAt)), value: (a) => a.createdAt },
    { key: 'clientName', header: 'Cliente' },
    { key: 'amount', header: 'Valor', align: 'right', render: (a) => fmtMoney(a.amount) },
    { key: 'status', header: 'Estado', render: (a) => <Badge tone={statusOf(a.status).tone}>{statusOf(a.status).label}</Badge>, value: (a) => statusOf(a.status).label },
    { key: 'advanceInvoiceNumber', header: 'Fatura do sinal' },
    { key: 'receiptNumber', header: 'Recibo' },
    { key: 'appliedInvoiceNumber', header: 'Fatura final', render: (a) => a.appliedInvoiceNumber ?? '—' },
    { key: 'creditNoteNumber', header: 'Nota de crédito', render: (a) => a.creditNoteNumber ?? '—' },
    { key: 'notes', header: 'Observações', render: (a) => a.notes ?? '' },
  ];

  return (
    <>
      <PageHeader title="Adiantamentos" icon={<HiOutlineWallet />}
        subtitle="Sinais e adiantamentos de clientes: fatura com IVA no recebimento e desconto na fatura final, sem cobrar duas vezes."
        actions={<>
          <Button variant="outline" icon={<HiArrowPath />} onClick={() => list.refetch()}>Actualizar</Button>
          <ActionMenu label="Acções">
            <Button variant="outline" icon={<HiOutlinePrinter />} disabled={!selected} onClick={() => selected && printAdvance(selected)}>Imprimir Fatura</Button>
            <Button variant="outline" icon={<HiArrowUturnLeft />} disabled={!isOpen} title="O cliente desistiu: nota de crédito do sinal e saída do dinheiro da caixa (só gestão)"
              onClick={() => setDialog('refund')}>Devolver Sinal</Button>
            <Button variant="primary" icon={<HiOutlineLink />} disabled={!isOpen} title="Desconta o sinal na fatura final do mesmo cliente, sem nova entrada de caixa"
              onClick={() => setDialog('apply')}>Aplicar na Fatura</Button>
          </ActionMenu>
          <Button variant="success" icon={<HiOutlineHandRaised />} title="Emite a fatura de adiantamento (com IVA) e o recibo do valor recebido"
            onClick={() => setDialog('receive')}>Receber Sinal</Button>
        </>} />
      <KpiGrid>
        <KpiCard label="Em aberto" value={open.length} hint="Sinais por aplicar" icon={<HiOutlineClock />} tone="amber" />
        <KpiCard label="Valor em aberto" value={fmtMoney(sum(open, (a) => a.amount))} hint="Recebido e por descontar" icon={<HiOutlineCircleStack />} tone="blue" />
        <KpiCard label="Aplicados no mês" value={all.filter((a) => a.appliedAt && datePart(a.appliedAt) >= ms).length} hint="Descontados em faturas" icon={<HiOutlineCheckBadge />} tone="green" />
      </KpiGrid>
      {list.error && <ErrorState error={list.error} onRetry={() => list.refetch()} />}

      <DataTable columns={columns} rows={rows} loading={list.isLoading} searchPlaceholder="Cliente, fatura ou recibo…"
        onRowClick={(a) => setSelectedId(a.id ?? null)} selectedKey={selectedId}
        toolbar={<Select value={state} onChange={(e) => setState(e.target.value)} className="w-44"
          options={[{ value: '', label: 'Todos os estados' }, { value: 'OPEN', label: 'Em aberto' }, { value: 'APPLIED', label: 'Aplicado' }, { value: 'REFUNDED', label: 'Devolvido' }]} />} />

      {dialog === 'receive' && <ReceiveModal onClose={() => setDialog(null)} onSaved={(a) => { setDialog(null); setSelectedId(a.id ?? null); setPrintAsk(a); }} />}
      {dialog === 'apply' && selected && <ApplyModal advance={selected} all={all} onClose={() => setDialog(null)} />}
      {dialog === 'refund' && selected && <RefundModal advance={selected} onClose={() => setDialog(null)} />}

      <ConfirmDialog open={!!printAsk} onClose={() => setPrintAsk(null)} tone="primary" confirmLabel="Imprimir"
        title="Imprimir documentos do sinal" message={`Imprimir a fatura ${printAsk?.advanceInvoiceNumber ?? ''} e o recibo ${printAsk?.receiptNumber ?? ''}?`}
        onConfirm={() => { if (printAsk) printAdvance(printAsk); setPrintAsk(null); }} />
    </>
  );
}

function ReceiveModal({ onClose, onSaved }: { onClose: () => void; onSaved: (a: CustomerAdvanceDTO) => void }) {
  const clients = useClients();
  const accounts = useTreasuryAccounts();
  const warehouses = useSalesWarehouses();
  const [key] = useState(() => `ADV-${requestKey()}`);
  const [clientId, setClientId] = useState<number | null>(null);
  const [amount, setAmount] = useState('');
  const [method, setMethod] = useState('CASH');
  const [accountId, setAccountId] = useState<number | null>(null);
  const [notes, setNotes] = useState('');
  const [error, setError] = useState<string | null>(null);

  const save = useAction((req: ReceiveAdvanceRequest) => sectorAdvancesApi.receive(req), {
    success: (a) => `Sinal de ${fmtMoney(a.amount)} recebido: fatura ${a.advanceInvoiceNumber ?? ''} e recibo ${a.receiptNumber ?? ''}.`,
    invalidate: [KEY],
    onSuccess: onSaved,
  });

  const loading = clients.isLoading || accounts.isLoading || warehouses.isLoading;
  const accountList = accounts.data ?? [];
  const warehouseList = warehouses.data ?? [];
  const missingSetup = !loading && (accountList.length === 0 || warehouseList.length === 0);
  const effectiveAccount = accountId ?? accountList[0]?.id ?? null;

  const submit = () => {
    if (!clientId) return setError('Escolha o cliente.');
    const value = parseNum(amount);
    if (value === null || value <= 0) return setError('Indique o valor recebido.');
    setError(null);
    save.mutate({
      companyId: companyId(), clientId, warehouseId: warehouseList[0]?.id ?? null, treasuryAccountId: effectiveAccount,
      paymentMethod: method, amount: value, orderId: null, notes: notes.trim(), requestKey: key,
    });
  };

  return (
    <Modal open onClose={onClose} title="Receber Sinal" size="sm"
      footer={<><Button variant="outline" onClick={onClose}>Cancelar</Button>
        <Button variant="success" loading={save.isPending} disabled={loading || missingSetup} onClick={submit}>Receber e Emitir</Button></>}>
      {loading ? <Loading /> : missingSetup ? (
        <p className="text-sm text-amber-700 dark:text-amber-300">
          <b>Falta configuração.</b> É preciso pelo menos uma conta de tesouraria e um armazém de vendas para emitir a fatura do sinal.
        </p>
      ) : (
        <div className="form-flow">
          <p className="text-sm text-muted">
            Emite uma <b>fatura de adiantamento com IVA</b> e o <b>recibo</b> do valor recebido. O valor indicado já inclui IVA.
            Mais tarde o sinal é descontado na fatura final, sem nova entrada de caixa.
          </p>
          <EntitySelect label="Cliente" required hint="Só clientes identificados (não o Consumidor Final)" placeholder="Escolha o cliente"
            items={(clients.data ?? []).filter((c) => c.taxId !== '000000000')} getId={(c) => c.id}
            getLabel={(c) => `${c.name ?? ''}${c.taxId ? `  ·  NUIT ${c.taxId}` : ''}`} value={clientId} onChange={setClientId} />
          <Input label="Valor recebido (MT, com IVA)" required inputMode="decimal" value={amount} onChange={(e) => setAmount(e.target.value)} />
          <Select label="Forma de pagamento" value={method} onChange={(e) => setMethod(e.target.value)} options={METHODS} />
          <EntitySelect label="Conta de tesouraria" items={accountList} getId={(a) => a.id} getLabel={(a) => a.name ?? ''}
            value={effectiveAccount} onChange={setAccountId} />
          <Input label="Observações" value={notes} onChange={(e) => setNotes(e.target.value)} />
          {error && <p className="text-sm text-red-600">{error}</p>}
        </div>
      )}
    </Modal>
  );
}

function ApplyModal({ advance, all, onClose }: { advance: CustomerAdvanceDTO; all: CustomerAdvanceDTO[]; onClose: () => void }) {
  const invoices = useApi([...KEY, 'outstanding-invoices'], sectorLookups.getOutstandingInvoicesByCompany);
  const advanceInvoices = new Set(all.map((a) => a.advanceInvoiceId));
  const eligible = (invoices.data ?? []).filter((i) => i.clientId === advance.clientId && !advanceInvoices.has(i.id)
    && outstandingAmount(i) >= Number(advance.amount ?? 0));
  const [invoiceId, setInvoiceId] = useState<number | null>(null);
  const chosen = invoiceId ?? eligible[0]?.id ?? null;

  const apply = useAction((id: number) => sectorAdvancesApi.apply(advance.id!, id), {
    success: (a) => `Sinal aplicado na fatura ${a.appliedInvoiceNumber ?? ''} (nota de crédito ${a.creditNoteNumber ?? ''}, recibo ${a.offsetReceiptNumber ?? ''}).`,
    invalidate: [KEY],
    onSuccess: onClose,
  });

  return (
    <Modal open onClose={onClose} title="Aplicar Adiantamento" size="sm"
      footer={<><Button variant="outline" onClick={onClose}>Cancelar</Button>
        <Button loading={apply.isPending} disabled={!chosen} onClick={() => chosen && apply.mutate(chosen)}>Aplicar</Button></>}>
      {invoices.isLoading ? <Loading /> : invoices.error ? <ErrorState error={invoices.error} onRetry={() => invoices.refetch()} /> : eligible.length === 0 ? (
        <p className="text-sm text-slate-600 dark:text-slate-300">
          <b>Sem fatura final para aplicar.</b> {advance.clientName} não tem fatura por cobrar com pelo menos {fmtMoney(advance.amount)} em dívida.
          Emita primeiro a fatura final da encomenda.
        </p>
      ) : (
        <div className="space-y-3">
          <p className="text-sm text-slate-600 dark:text-slate-300">
            Sinal <b>{advance.advanceInvoiceNumber}</b> de <b>{fmtMoney(advance.amount)}</b> de {advance.clientName}.
          </p>
          <p className="text-sm text-muted">
            O sistema emite e aprova a <b>nota de crédito</b> da fatura do sinal (estorna o IVA) e um <b>recibo de compensação</b> na fatura final.
            A caixa não mexe: o dinheiro já entrou quando o sinal foi recebido.
          </p>
          <EntitySelect label="Fatura final" items={eligible} getId={(i) => i.id}
            getLabel={(i) => `${i.invoiceNumber ?? ''}  ·  em dívida ${fmtMoney(outstandingAmount(i))}`} value={chosen} onChange={setInvoiceId} />
        </div>
      )}
    </Modal>
  );
}

function RefundModal({ advance, onClose }: { advance: CustomerAdvanceDTO; onClose: () => void }) {
  const [reason, setReason] = useState('');
  const refund = useAction((r: string) => sectorAdvancesApi.refund(advance.id!, r), {
    success: (a) => `Sinal devolvido a ${advance.clientName ?? ''} (nota de crédito ${a.creditNoteNumber ?? ''}).`,
    invalidate: [KEY],
    onSuccess: onClose,
  });
  return (
    <Modal open onClose={onClose} title="Devolver Sinal" size="sm"
      footer={<><Button variant="outline" onClick={onClose}>Cancelar</Button>
        <Button variant="danger" loading={refund.isPending} disabled={!reason.trim()} onClick={() => refund.mutate(reason.trim())}>Devolver</Button></>}>
      <div className="space-y-3">
        <p className="text-sm text-slate-600 dark:text-slate-300">
          Devolver <b>{fmtMoney(advance.amount)}</b> a {advance.clientName}. É emitida e aprovada a <b>nota de crédito</b> da fatura {advance.advanceInvoiceNumber} e
          o recibo {advance.receiptNumber} é anulado: o dinheiro sai da caixa. Esta operação não se desfaz.
        </p>
        <Input label="Motivo" required hint="Ex.: cliente desistiu da encomenda" value={reason} onChange={(e) => setReason(e.target.value)} autoFocus />
      </div>
    </Modal>
  );
}
