/**
 * Desempenho Comercial — equivalente web do PerformancePanel do desktop:
 * Metas Comerciais · Progresso em Tempo Real · Ranking da Equipa · Prémios & Bónus.
 */
import { HiOutlineChartBar, HiOutlineGift, HiOutlineTrophy, HiOutlineViewfinderCircle } from 'react-icons/hi2';
import { PageHeader, Tabs, useTab } from '@/components/ui';
import { GoalsTab } from './GoalsTab';
import { BonusTab, ProgressTab, RankingTab } from './OtherTabs';

export default function DesempenhoPage() {
  const [tab, setTab] = useTab('metas');
  return (
    <>
      <PageHeader title="Desempenho Comercial" subtitle="Metas, progresso, ranking da equipa e prémios" icon={<HiOutlineTrophy />} />
      <Tabs active={tab} onChange={setTab} tabs={[
        { id: 'metas', label: 'Metas Comerciais', icon: <HiOutlineViewfinderCircle /> },
        { id: 'progresso', label: 'Progresso em Tempo Real', icon: <HiOutlineChartBar /> },
        { id: 'ranking', label: 'Ranking da Equipa', icon: <HiOutlineTrophy /> },
        { id: 'premios', label: 'Prémios & Bónus', icon: <HiOutlineGift /> },
      ]} />
      {tab === 'metas' && <GoalsTab />}
      {tab === 'progresso' && <ProgressTab />}
      {tab === 'ranking' && <RankingTab />}
      {tab === 'premios' && <BonusTab />}
    </>
  );
}
