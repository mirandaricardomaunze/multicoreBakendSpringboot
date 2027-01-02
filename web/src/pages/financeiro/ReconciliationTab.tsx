/**
 * Separador "Reconciliação Bancária" — BankReconciliationPanel + OperationsCoordinator + MatchDialogs do desktop.
 * Conta bancária → extracto → linhas; auto-conciliar, conciliar manualmente, lançar encargo, desfazer, relatório PDF, fechar.
 */
import { useEffect, useMemo, useState } from 'react';
import toast from 'react-hot-toast';
import {
  HiArrowPath, HiOutlineArrowUturnLeft, HiOutlineBuildingLibrary, HiOutlineDocumentArrowDown, HiOutlineDocumentArrowUp,
  HiOutlineClock, HiOutlineLink, HiOutlineLockClosed, HiOutlineReceiptPercent, HiOutlineScale, HiOutlineSparkles, HiOutlineBookOpen,
} from 'react-icons/hi2';
import {
  Badge, Button, Card, ConfirmDialog, DataTable, EmptyState, Input, KpiCard, KpiGrid, Modal, ReasonDialog, Select, type Column, ActionMenu } from '@/components/ui';
import { openBlob } from '@/api/http';
import { useAction, useApi } from '@/hooks/api';
import { financeApi } from '@/api/modules/finance';
import { bankReconciliationApi } from '@/api/modules/financeReconciliation';
import type { BankStatementDTO, BankStatementItemDTO, TreasuryAccountDTO, TreasuryTransactionDTO } from '@/contracts/generated';
import { fmtDate, fmtMoney } from '@/lib/format';
import { ImportStatementDialog } from './ImportStatementDialog';
import { parseAmount } from './shared';

const ITEM_STATUS: Record<string, { label: string; tone: 'green' | 'amber' | 'slate' }> = {
  MATCHED: { label: 'Conciliado', tone: 'green' }, UNMATCHED: { label: 'Pendente', tone: 'amber' }, IGNORED: { label: 'Ignorado', tone: 'slate' },
};
const STATEMENT_STATUS: Record<string, string> = { OPEN: 'Aberto', RECONCILED: 'Reconciliado', CLOSED: 'Fechado' };

export function ReconciliationTab({ accounts }: { accounts: TreasuryAccountDTO[] }) {
  const bankAccounts = useMemo(() => accounts.filter((a) => a.accountType !== 'CASH'), [accounts]);
  const [accountId, setAccountId] = useState<number | null>(null);
  const [statementId, setStatementId] = useState<number | null>(null);
  const [selected, setSelected] = useState<BankStatementItemDTO | null>(null);
  const [statusFilter, setStatusFilter] = useState('');
  const [dialog, setDialog] = useState<'import' | 'match' | 'expense' | 'close' | 'justify' | null>(null);

  useEffect(() => {
    if (bankAccounts.length && !bankAccounts.some((a) => a.id === accountId)) setAccountId(bankAccounts[0].id ?? null);
  }, [bankAccounts, accountId]);

  const transactions = useApi(['finance', 'transactions', 'all'], financeApi.getAllTransactions);
  const statements = useApi(['finance', 'reconciliation', 'statements', accountId], () => bankReconciliationApi.getStatements(accountId), { enabled: accountId != null });
  useEffect(() => {
    const list = statements.data ?? [];
    if (!list.some((s) => s.id === statementId)) setStatementId(list[0]?.id ?? null);
  }, [statements.data, statementId]);
  const statement = (statements.data ?? []).find((s) => s.id === statementId) ?? null;

  const items = useApi(['finance', 'reconciliation', 'items', statementId], () => bankReconciliationApi.getItems(statementId!), { enabled: statementId != null });
  const summary = useApi(['finance', 'reconciliation', 'summary', statement?.treasuryAccountId],
    () => bankReconciliationApi.getSummary(statement!.treasuryAccountId!), { enabled: statement?.treasuryAccountId != null });

  useEffect(() => setSelected(null), [statementId]);

  const currentItems = statementId != null ? items.data ?? [] : [];
  const visible = currentItems.filter((i) => !statusFilter || i.status === statusFilter);
  const isClosed = statement?.status === 'CLOSED';
  const s = statementId != null ? summary.data : undefined;
  const diffZero = (s?.difference ?? 0) === 0;
  const sel = selected ? currentItems.find((i) => i.id === selected.id) ?? null : null;
  const canMatch = !isClosed && sel?.status === 'UNMATCHED';
  const canExpense = canMatch && (sel?.amount ?? 0) < 0;
  const canUnmatch = !isClosed && sel?.status === 'MATCHED';
  const txById = useMemo(() => new Map((transactions.data ?? []).map((t) => [t.id, t])), [transactions.data]);

  const inv = [['finance', 'reconciliation'], ['finance', 'transactions'], ['finance', 'accounts']];
  const autoMatch = useAction(() => bankReconciliationApi.autoMatch(statementId!), {
    success: (r) => `Auto-conciliação concluída: ${String((r as Record<string, unknown> | undefined)?.matchedCount ?? 0)} movimentos associados.`,
    invalidate: inv,
  });
  const unmatch = useAction((item: BankStatementItemDTO) => bankReconciliationApi.unmatch(item.id!), {
    success: () => `Conciliação do movimento «${sel?.description ?? ''}» desfeita.`, invalidate: inv,
  });
  const close = useAction((justification: string | null) => bankReconciliationApi.closeStatement(statementId!, justification), {
    success: () => `Extracto ${statement?.statementReference ?? ''} fechado e reconciliado.`, invalidate: inv, onSuccess: () => setDialog(null),
  });
  const pdf = useAction(() => openBlob(bankReconciliationApi.downloadReportPdf(statementId!)));
  const pending = currentItems.filter((i) => i.status === 'UNMATCHED').length;

  const startClose = () => setDialog(pending > 0 ? 'justify' : 'close');
  const linked = (id?: number | null) => {
    if (id == null) return '—';
    const t = txById.get(id);
    return t ? `#TX-${id} (${t.description ?? ''})` : `#TX-${id}`;
  };

  const columns: Column<BankStatementItemDTO>[] = [
    { key: 'transactionDate', header: 'Data', render: (i) => fmtDate(i.transactionDate) },
    { key: 'description', header: 'Descrição do Movimento' },
    { key: 'reference', header: 'Referência', render: (i) => i.reference || '—' },
    { key: 'amount', header: 'Valor', align: 'right', render: (i) => <span className={(i.amount ?? 0) < 0 ? 'text-red-600' : ''}>{fmtMoney(i.amount)}</span> },
    { key: 'status', header: 'Estado', value: (i) => ITEM_STATUS[i.status ?? '']?.label,
      render: (i) => <Badge tone={ITEM_STATUS[i.status ?? '']?.tone ?? 'slate'}>{ITEM_STATUS[i.status ?? '']?.label ?? i.status}</Badge> },
    { key: 'matchedTransactionId', header: 'Transacção Vinculada (ERP)', value: (i) => linked(i.matchedTransactionId), render: (i) => linked(i.matchedTransactionId) },
  ];

  if (bankAccounts.length === 0) {
    return <EmptyState title="Sem contas bancárias" description="Registe uma conta de tesouraria do tipo banco para reconciliar extractos." />;
  }

  return (
    <>
      <KpiGrid>
        <KpiCard label="Saldo no Extracto" value={fmtMoney(s?.bankBalance ?? 0)} hint="Posição bancária oficial" icon={<HiOutlineBuildingLibrary />} tone="blue" />
        <KpiCard label="Saldo no Sistema" value={fmtMoney(s?.systemBalance ?? 0)} hint="Tesouraria Multicore ERP" icon={<HiOutlineBookOpen />} tone="slate" />
        <KpiCard label="Diferença" value={<span className={diffZero ? 'text-emerald-600' : 'text-red-600'}>{fmtMoney(s?.difference ?? 0)}</span>}
          hint="Zero indica conciliação perfeita" icon={<HiOutlineScale />} tone={diffZero ? 'green' : 'red'} />
        <KpiCard label="Movimentos Pendentes" value={s?.totalPendingItems ?? 0} hint="Itens por reconciliar" icon={<HiOutlineClock />}
          tone={(s?.totalPendingItems ?? 0) > 0 ? 'amber' : 'green'} />
      </KpiGrid>

      <Card className="mb-4" bodyClassName="flex flex-wrap items-end gap-3">
        <Select label="Conta" value={accountId ?? ''} onChange={(e) => setAccountId(Number(e.target.value))} containerClassName="w-96"
          options={bankAccounts.map((a) => ({ value: a.id!, label: `${a.name} (${a.accountNumber ?? '—'})` }))} />
        <Select label="Extracto" value={statementId ?? ''} onChange={(e) => setStatementId(e.target.value ? Number(e.target.value) : null)} containerClassName="w-64"
          placeholder={(statements.data ?? []).length ? undefined : 'Sem Extractos'}
          options={(statements.data ?? []).map((st: BankStatementDTO) => ({ value: st.id!, label: `${st.statementReference} (${STATEMENT_STATUS[st.status ?? ''] ?? st.status})` }))} />
        <Select label="Estado" value={statusFilter} onChange={(e) => setStatusFilter(e.target.value)} containerClassName="w-44"
          options={[{ value: '', label: 'Todos os estados' }, { value: 'MATCHED', label: 'Conciliado' }, { value: 'UNMATCHED', label: 'Pendente' }, { value: 'IGNORED', label: 'Ignorado' }]} />
        <div className="ml-auto flex flex-wrap gap-2">
          <Button variant="outline" icon={<HiArrowPath />} onClick={() => { statements.refetch(); items.refetch(); summary.refetch(); transactions.refetch(); }}>Actualizar</Button>
          <Button icon={<HiOutlineDocumentArrowUp />} onClick={() => setDialog('import')}>Importar Extracto</Button>
        </div>
      </Card>

      <div className="mb-3 flex flex-wrap gap-2">
        <Button size="sm" variant="success" icon={<HiOutlineSparkles />} disabled={!statement || isClosed} loading={autoMatch.isPending} onClick={() => autoMatch.mutate()}>Auto-Conciliar</Button>
        <ActionMenu label="Acções">
          <Button size="sm" icon={<HiOutlineLink />} disabled={!canMatch} onClick={() => setDialog('match')}>Conciliar Manualmente</Button>
          <Button size="sm" variant="secondary" icon={<HiOutlineReceiptPercent />} disabled={!canExpense} onClick={() => setDialog('expense')}>Lançar Encargo</Button>
          <Button size="sm" variant="danger" icon={<HiOutlineArrowUturnLeft />} disabled={!canUnmatch} loading={unmatch.isPending} onClick={() => sel && unmatch.mutate(sel)}>Desfazer Vínculo</Button>
          <Button size="sm" variant="outline" icon={<HiOutlineDocumentArrowDown />} disabled={!statement} loading={pdf.isPending} onClick={() => pdf.mutate()}>Relatório (PDF)</Button>
          <Button size="sm" variant="danger" icon={<HiOutlineLockClosed />} disabled={!statement || isClosed || !diffZero} onClick={startClose}
            title="Fechar e trancar este extracto bancário reconciliado">Fechar Extracto</Button>
        </ActionMenu>
      </div>

      <DataTable columns={columns} rows={visible} loading={items.isLoading && statementId != null} searchPlaceholder="Filtrar descrição ou referência…"
        onRowClick={setSelected} selectedKey={sel?.id ?? null}
        empty={<EmptyState title={statement ? 'Sem movimentos' : 'Sem extractos'} description={statement ? undefined : 'Importe um extracto bancário para começar.'} />} />

      {dialog === 'import' && accountId != null && (
        <ImportStatementDialog account={bankAccounts.find((a) => a.id === accountId)!} onClose={() => setDialog(null)} />
      )}
      {dialog === 'match' && sel && accountId != null && (
        <ManualMatchDialog item={sel} candidates={(transactions.data ?? []).filter((t) => t.accountId === accountId && (t.amount ?? 0) === Math.abs(sel.amount ?? 0))}
          onClose={() => setDialog(null)} />
      )}
      {dialog === 'expense' && sel && <ExpenseDialog item={sel} onClose={() => setDialog(null)} />}
      <ConfirmDialog open={dialog === 'close'} onClose={() => setDialog(null)} loading={close.isPending} title="Fechar Reconciliação" confirmLabel="Fechar Extracto"
        message={`Tem a certeza que deseja fechar este extracto (${statement?.statementReference ?? ''})? Uma vez fechado, as vinculações não poderão ser alteradas.`}
        onConfirm={() => close.mutate(null)} />
      <ReasonDialog open={dialog === 'justify'} onClose={() => setDialog(null)} loading={close.isPending} label="Justificação" confirmLabel="Fechar Extracto"
        title={`Fechar com ${pending} ${pending === 1 ? 'linha' : 'linhas'} por conciliar`}
        onConfirm={(reason) => close.mutate(reason)} />
    </>
  );
}

function ManualMatchDialog({ item, candidates, onClose }: { item: BankStatementItemDTO; candidates: TreasuryTransactionDTO[]; onClose: () => void }) {
  const [txId, setTxId] = useState(String(candidates[0]?.id ?? ''));
  const match = useAction(() => bankReconciliationApi.manualMatch({ statementItemId: item.id!, treasuryTransactionId: Number(txId) }), {
    success: `Movimento «${item.description ?? ''}» conciliado manualmente.`,
    invalidate: [['finance', 'reconciliation']], onSuccess: onClose,
  });
  return (
    <Modal open onClose={onClose} title="Conciliar Manualmente" size="md"
      footer={<><Button variant="outline" onClick={onClose}>Cancelar</Button>
        <Button loading={match.isPending} onClick={() => (txId ? match.mutate() : toast.error('Seleccione uma transacção para vincular.'))}>Vincular</Button></>}>
      <p className="mb-3 text-sm text-muted">Associe este movimento bancário a uma transacção da tesouraria</p>
      <div className="form-flow">
        <Input label="Item do Extracto" containerClassName="field-full" readOnly value={`${item.description ?? ''} (${fmtMoney(item.amount)})`} />
        <Select label="Transacção de Tesouraria" containerClassName="field-full" value={txId} onChange={(e) => setTxId(e.target.value)}
          placeholder={candidates.length ? undefined : 'Nenhuma transacção compatível encontrada'}
          options={candidates.map((t) => ({ value: String(t.id), label: `#TX-${t.id} | ${fmtDate(t.transactionDate)} | ${t.description ?? ''} (${fmtMoney(t.amount)})` }))} />
      </div>
    </Modal>
  );
}

function ExpenseDialog({ item, onClose }: { item: BankStatementItemDTO; onClose: () => void }) {
  const [description, setDescription] = useState(item.description ?? '');
  const [amount, setAmount] = useState(String(Math.abs(item.amount ?? 0)));
  const save = useAction(() => {
    const value = parseAmount(amount);
    if (value == null || value <= 0) return Promise.reject(new Error('Indique um valor válido para o encargo.'));
    return bankReconciliationApi.createExpenseAndMatch({ statementItemId: item.id!, description: description.trim(), amount: value });
  }, {
    success: `Encargo bancário «${description.trim()}» debitado e conciliado.`,
    invalidate: [['finance']], onSuccess: onClose,
  });
  return (
    <Modal open onClose={onClose} title="Lançar Encargo Bancário" size="sm"
      footer={<><Button variant="outline" onClick={onClose}>Cancelar</Button><Button loading={save.isPending} onClick={() => save.mutate()}>Lançar e Conciliar</Button></>}>
      <p className="mb-3 text-sm text-muted">Cria saída na tesouraria e concilia imediatamente o movimento</p>
      <div className="form-flow">
        <Input label="Descrição do Encargo" value={description} onChange={(e) => setDescription(e.target.value)} />
        <Input label="Valor do Encargo (MT)" inputMode="decimal" value={amount} onChange={(e) => setAmount(e.target.value)} />
      </div>
    </Modal>
  );
}
