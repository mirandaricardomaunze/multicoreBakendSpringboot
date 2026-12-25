/** Separador "Contas" — Contas de Tesouraria & Saldos (FinanceiroPanel.createAccountsTab). */
import { useState } from 'react';
import { HiArrowPath, HiOutlineBanknotes, HiOutlineBuildingLibrary, HiOutlineWallet, HiPlus } from 'react-icons/hi2';
import { Badge, Button, DataTable, DetailList, EmptyState, KpiCard, KpiGrid, Modal, type Column } from '@/components/ui';
import type { TreasuryAccountDTO } from '@/contracts/generated';
import { fmtMoney } from '@/lib/format';
import { useIsManager } from '@/hooks/useAccess';
import { accountTypeLabel } from './shared';
import { OpenAccountDialog } from './OpenAccountDialog';

export function AccountsTab({ accounts, loading, onRefresh }: { accounts: TreasuryAccountDTO[]; loading: boolean; onRefresh: () => void }) {
  const [peek, setPeek] = useState<TreasuryAccountDTO | null>(null);
  const [opening, setOpening] = useState(false);
  const canOpen = useIsManager();
  const sum = (type: string) => accounts.filter((a) => a.accountType === type).reduce((s, a) => s + (a.balance ?? 0), 0);
  const total = accounts.reduce((s, a) => s + (a.balance ?? 0), 0);

  const columns: Column<TreasuryAccountDTO>[] = [
    { key: 'name', header: 'Conta de Tesouraria' },
    { key: 'accountType', header: 'Tipo', value: (a) => accountTypeLabel(a.accountType),
      render: (a) => <Badge tone={a.accountType === 'BANK' ? 'blue' : 'green'}>{a.accountType === 'CASH' ? 'CAIXA' : 'BANCO'}</Badge> },
    { key: 'accountNumber', header: 'IBAN / Nº Conta' },
    { key: 'balance', header: 'Saldo Actual', align: 'right', render: (a) => <span className="font-semibold">{fmtMoney(a.balance)}</span> },
  ];

  return (
    <>
      <KpiGrid>
        <KpiCard label="Saldo total" value={fmtMoney(total)} icon={<HiOutlineBanknotes />} tone="blue" />
        <KpiCard label="Caixa" value={fmtMoney(sum('CASH'))} icon={<HiOutlineWallet />} tone="green" />
        <KpiCard label="Bancos" value={fmtMoney(sum('BANK'))} icon={<HiOutlineBuildingLibrary />} tone="amber" />
        <KpiCard label="Contas" value={accounts.length} icon={<HiOutlineWallet />} tone="slate" />
      </KpiGrid>
      <DataTable columns={columns} rows={accounts} loading={loading} searchPlaceholder="Conta ou IBAN…" onRowClick={setPeek}
        empty={canOpen ? <EmptyState title="Ainda não há contas de tesouraria." description="Use «Nova conta» para abrir a caixa da loja ou uma conta bancária. O POS precisa de uma." /> : undefined}
        toolbar={<>
          {canOpen && <Button size="sm" icon={<HiPlus />} onClick={() => setOpening(true)}>Nova conta</Button>}
          <Button size="sm" variant="outline" icon={<HiArrowPath />} onClick={onRefresh}>Actualizar</Button>
        </>} />
      {opening && <OpenAccountDialog onClose={() => setOpening(false)} />}
      <Modal open={!!peek} onClose={() => setPeek(null)} title={peek?.name ?? ''} size="sm">
        {peek && <DetailList items={[
          ['Tipo', accountTypeLabel(peek.accountType)],
          ['IBAN / Conta', peek.accountNumber ?? '—'],
          ['Saldo Actual', fmtMoney(peek.balance)],
        ]} />}
      </Modal>
    </>
  );
}
