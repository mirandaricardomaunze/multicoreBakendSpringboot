/**
 * Tesouraria — FinanceiroPanel do desktop.
 * Separadores: Contas, Fluxo de Caixa (movimentos + recebimentos), Reconciliação Bancária, Projecção Previsional e Câmbios.
 */
import { HiOutlineArrowsRightLeft, HiOutlineBanknotes, HiOutlineBuildingLibrary, HiOutlineChartBar, HiOutlineCurrencyDollar, HiOutlineWallet } from 'react-icons/hi2';
import { ErrorState, PageHeader, Tabs, useTab } from '@/components/ui';
import { useApi } from '@/hooks/api';
import { financeApi } from '@/api/modules/finance';
import { AccountsTab } from './AccountsTab';
import { MovementsTab } from './MovementsTab';
import { ReconciliationTab } from './ReconciliationTab';
import { ForecastTab } from './ForecastTab';
import { ExchangeRatesTab } from './ExchangeRatesTab';

export default function FinanceiroPage() {
  const [tab, setTab] = useTab('contas');
  const accounts = useApi(['finance', 'accounts'], financeApi.getAllAccounts);
  const list = accounts.data ?? [];

  return (
    <>
      <PageHeader title="Tesouraria" subtitle="Contas, movimentos, reconciliação bancária e previsão de liquidez" icon={<HiOutlineBanknotes />} />
      <Tabs active={tab} onChange={setTab} tabs={[
        { id: 'contas', label: 'Contas', icon: <HiOutlineWallet /> },
        { id: 'fluxo', label: 'Fluxo de Caixa', icon: <HiOutlineArrowsRightLeft /> },
        { id: 'reconciliacao', label: 'Reconciliação Bancária', icon: <HiOutlineBuildingLibrary /> },
        { id: 'previsao', label: 'Projecção Previsional', icon: <HiOutlineChartBar /> },
        { id: 'cambios', label: 'Câmbios', icon: <HiOutlineCurrencyDollar /> },
      ]} />
      {accounts.error && tab !== 'previsao' && tab !== 'cambios'
        ? <ErrorState error={accounts.error} onRetry={() => accounts.refetch()} />
        : <>
          {tab === 'contas' && <AccountsTab accounts={list} loading={accounts.isLoading} onRefresh={() => accounts.refetch()} />}
          {tab === 'fluxo' && <MovementsTab accounts={list} />}
          {tab === 'reconciliacao' && <ReconciliationTab accounts={list} />}
          {tab === 'previsao' && <ForecastTab />}
          {tab === 'cambios' && <ExchangeRatesTab />}
        </>}
    </>
  );
}
