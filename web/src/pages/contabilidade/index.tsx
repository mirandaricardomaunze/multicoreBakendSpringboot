/**
 * Contabilidade — gui/accounting/AccountingPanel do desktop.
 * Plano de contas, diário, balancete, razão, orçamento, real vs orçado, demonstrações, resultados por centro,
 * períodos e centros de custo. Cliente fino: todos os cálculos vêm do backend.
 */
import {
  HiOutlineBookOpen, HiOutlineCalculator, HiOutlineChartBar, HiOutlineCircleStack, HiOutlineListBullet, HiOutlineLockClosed,
  HiOutlinePresentationChartLine, HiOutlineRectangleGroup, HiOutlineScale, HiOutlineShare, HiOutlineSquares2X2,
} from 'react-icons/hi2';
import { PageHeader, Tabs, useTab } from '@/components/ui';
import { ChartTab } from './ChartTab';
import { JournalTab } from './JournalTab';
import { CostCenterResultTab, LedgerTab, StatementsTab, TrialBalanceTab } from './ReportsTabs';
import { BudgetTab } from './BudgetTab';
import { VarianceTab } from './VarianceTab';
import { PeriodsTab } from './PeriodsTab';
import { CostCentersTab } from './CostCentersTab';

export default function ContabilidadePage() {
  const [tab, setTab] = useTab('plano');
  return (
    <>
      <PageHeader title="Contabilidade" subtitle="PGC-NIRF: plano de contas, diário, balancete, razão, orçamento e demonstrações financeiras"
        icon={<HiOutlineCalculator />} />
      <Tabs active={tab} onChange={setTab} tabs={[
        { id: 'plano', label: 'Plano de Contas', icon: <HiOutlineSquares2X2 /> },
        { id: 'diario', label: 'Diário', icon: <HiOutlineBookOpen /> },
        { id: 'balancete', label: 'Balancete', icon: <HiOutlineScale /> },
        { id: 'razao', label: 'Razão', icon: <HiOutlineListBullet /> },
        { id: 'orcamento', label: 'Orçamento', icon: <HiOutlineCircleStack /> },
        { id: 'real-orcado', label: 'Real vs Orçado', icon: <HiOutlineChartBar /> },
        { id: 'demonstracoes', label: 'Demonstrações', icon: <HiOutlinePresentationChartLine /> },
        { id: 'resultados-centro', label: 'Resultados por centro', icon: <HiOutlineShare /> },
        { id: 'periodos', label: 'Períodos', icon: <HiOutlineLockClosed /> },
        { id: 'centros', label: 'Centros de custo', icon: <HiOutlineRectangleGroup /> },
      ]} />
      {tab === 'plano' && <ChartTab />}
      {tab === 'diario' && <JournalTab />}
      {tab === 'balancete' && <TrialBalanceTab />}
      {tab === 'razao' && <LedgerTab />}
      {tab === 'orcamento' && <BudgetTab />}
      {tab === 'real-orcado' && <VarianceTab />}
      {tab === 'demonstracoes' && <StatementsTab />}
      {tab === 'resultados-centro' && <CostCenterResultTab />}
      {tab === 'periodos' && <PeriodsTab />}
      {tab === 'centros' && <CostCentersTab />}
    </>
  );
}
