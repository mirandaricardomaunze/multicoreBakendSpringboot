/** Separador "Fluxo de Caixa" — histórico paginado de transacções + Registar Recebimento (TreasuryReceiptDialog). */
import { useMemo, useState } from 'react';
import { HiArrowPath, HiOutlineBanknotes } from 'react-icons/hi2';
import toast from 'react-hot-toast';
import { Badge, Button, DataTable, DetailList, Modal, Pager, Select, type Column } from '@/components/ui';
import { useAction, useApi } from '@/hooks/api';
import { financeApi } from '@/api/modules/finance';
import type { InvoiceDTO, TreasuryAccountDTO, TreasuryTransactionDTO } from '@/contracts/generated';
import { fmtDateTime, fmtMoney } from '@/lib/format';

const PAGE_SIZE = 50;
const isEntry = (t: TreasuryTransactionDTO) => (t.transactionType ?? '').toUpperCase() === 'DEBIT';
const signed = (t: TreasuryTransactionDTO) => (isEntry(t) ? (t.amount ?? 0) : -(t.amount ?? 0));

export function MovementsTab({ accounts }: { accounts: TreasuryAccountDTO[] }) {
  const [page, setPage] = useState(0);
  const [type, setType] = useState('');
  const [peek, setPeek] = useState<TreasuryTransactionDTO | null>(null);
  const [receiptOpen, setReceiptOpen] = useState(false);
  const txPage = useApi(['finance', 'transactions', page], () => financeApi.getTransactionsPage(page, PAGE_SIZE));
  const invoices = useApi(['finance', 'collectable-invoices'], financeApi.getAllInvoices);
  const collectable = useMemo(
    () => (invoices.data ?? []).filter((i) => i.status === 'APPROVED' || i.status === 'PARTIALLY_PAID'),
    [invoices.data],
  );

  const rows = useMemo(() => (txPage.data?.items ?? []).filter((t) => !type || (type === 'IN' ? isEntry(t) : !isEntry(t))), [txPage.data, type]);

  const columns: Column<TreasuryTransactionDTO>[] = [
    { key: 'transactionDate', header: 'Data', render: (t) => fmtDateTime(t.transactionDate) },
    { key: 'accountName', header: 'Conta' },
    { key: 'description', header: 'Descrição' },
    { key: 'transactionType', header: 'Tipo', value: (t) => (isEntry(t) ? 'Entrada' : 'Saída'),
      render: (t) => <Badge tone={isEntry(t) ? 'green' : 'red'}>{isEntry(t) ? 'Entrada' : 'Saída'}</Badge> },
    { key: 'amount', header: 'Valor', align: 'right', value: signed,
      render: (t) => <span className={isEntry(t) ? 'text-emerald-600' : 'text-red-600'}>{fmtMoney(signed(t))}</span> },
  ];

  const openReceipt = () => {
    if (collectable.length === 0) { toast('Não existem faturas aprovadas pendentes de recebimento.'); return; }
    if (accounts.length === 0) { toast.error('Configure uma conta de tesouraria antes de registar o recebimento.'); return; }
    setReceiptOpen(true);
  };

  return (
    <>
      <DataTable columns={columns} rows={rows} loading={txPage.isLoading} searchPlaceholder="Conta ou descrição…" pageSize={PAGE_SIZE}
        onRowClick={setPeek}
        toolbar={<>
          <Select value={type} onChange={(e) => setType(e.target.value)} className="w-40"
            options={[{ value: '', label: 'Todos os tipos' }, { value: 'IN', label: 'Entrada' }, { value: 'OUT', label: 'Saída' }]} />
          <Button size="sm" variant="outline" icon={<HiArrowPath />} onClick={() => { txPage.refetch(); invoices.refetch(); }}>Actualizar</Button>
          <Button size="sm" variant="success" icon={<HiOutlineBanknotes />} onClick={openReceipt}>Registar Recebimento</Button>
        </>} />
      {txPage.data && <Pager page={txPage.data.page} totalPages={txPage.data.totalPages} totalElements={txPage.data.totalElements} onChange={setPage} />}

      <Modal open={!!peek} onClose={() => setPeek(null)} title={peek?.description ?? 'Movimento'} size="sm">
        {peek && <DetailList items={[
          ['Conta', peek.accountName], ['Data Operação', fmtDateTime(peek.transactionDate)],
          ['Tipo Movimento', isEntry(peek) ? 'Entrada' : 'Saída'], ['Valor', fmtMoney(signed(peek))],
        ]} />}
      </Modal>

      {receiptOpen && <ReceiptDialog invoices={collectable} accounts={accounts} onClose={() => setReceiptOpen(false)} />}
    </>
  );
}

function ReceiptDialog({ invoices, accounts, onClose }: { invoices: InvoiceDTO[]; accounts: TreasuryAccountDTO[]; onClose: () => void }) {
  const [invoiceId, setInvoiceId] = useState(String(invoices[0]?.id ?? ''));
  const [accountId, setAccountId] = useState(String(accounts[0]?.id ?? ''));
  const invoice = invoices.find((i) => String(i.id) === invoiceId);
  const account = accounts.find((a) => String(a.id) === accountId);
  const pay = useAction(() => financeApi.payInvoice(invoice!.id!, account!.id!), {
    success: () => `Recebimento da fatura ${invoice?.invoiceNumber} (${fmtMoney(invoice?.totalAmount)}) registado em ${account?.name}.`,
    invalidate: [['finance']],
    onSuccess: onClose,
  });
  return (
    <Modal open onClose={onClose} title="Registar Recebimento" size="sm"
      footer={<><Button variant="outline" onClick={onClose}>Cancelar</Button>
        <Button variant="success" loading={pay.isPending} disabled={!invoice || !account} onClick={() => pay.mutate()}>Receber</Button></>}>
      <p className="mb-3 text-sm text-muted">Liquidação de fatura aprovada</p>
      <div className="form-flow">
        <Select label="Fatura Aprovada" value={invoiceId} onChange={(e) => setInvoiceId(e.target.value)}
          options={invoices.map((i) => ({ value: String(i.id), label: `${i.invoiceNumber} - ${i.clientName ?? i.customerName ?? ''} (${fmtMoney(i.totalAmount)})` }))} />
        <Select label="Conta de Recebimento" value={accountId} onChange={(e) => setAccountId(e.target.value)}
          options={accounts.map((a) => ({ value: String(a.id), label: a.name ?? '' }))} />
      </div>
    </Modal>
  );
}
