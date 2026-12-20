/**
 * Preços — equivalente web de SectorModules.addPrices do desktop:
 * separadores «Tabelas de Preço» (PriceListsPanel) e «Promoções de Loja» (PromotionsPanel).
 */
import { HiOutlineCheckCircle, HiOutlineListBullet, HiOutlineReceiptPercent, HiOutlineTag, HiOutlineUsers } from 'react-icons/hi2';
import { KpiCard, KpiGrid, PageHeader, Tabs, useTab } from '@/components/ui';
import { useApi } from '@/hooks/api';
import { sectorPricingApi } from '@/api/modules/sectorPricing';
import { fmtInt } from '@/lib/format';
import { sum } from '@/components/sector/shared';
import { PriceListsTab } from './PriceListsTab';
import { PromotionsTab } from './PromotionsTab';
import { PRICE_LISTS_KEY } from './keys';

export default function PrecosPage() {
  const [tab, setTab] = useTab('lists');
  const lists = useApi([...PRICE_LISTS_KEY], sectorPricingApi.lists);
  const all = lists.data ?? [];

  return (
    <>
      <PageHeader title="Preços" icon={<HiOutlineTag />}
        subtitle="Tabelas de preço por tipo de cliente (empreiteiro, revendedor, funcionário) e promoções de loja." />
      <KpiGrid>
        <KpiCard label="Tabelas activas" hint="Em vigor hoje" tone="green" icon={<HiOutlineCheckCircle />}
          value={lists.isLoading ? '…' : fmtInt(all.filter((l) => l.active).length)} />
        <KpiCard label="Clientes com tabela" hint="Pagam o preço da tabela" tone="blue" icon={<HiOutlineUsers />}
          value={lists.isLoading ? '…' : fmtInt(sum(all, (l) => l.clientCount))} />
        <KpiCard label="Preços definidos" hint="Linhas em todas as tabelas" tone="slate" icon={<HiOutlineListBullet />}
          value={lists.isLoading ? '…' : fmtInt(sum(all, (l) => l.itemCount))} />
      </KpiGrid>
      <Tabs active={tab} onChange={setTab} tabs={[
        { id: 'lists', label: 'Tabelas de Preço', icon: <HiOutlineTag /> },
        { id: 'promotions', label: 'Promoções de Loja', icon: <HiOutlineReceiptPercent /> },
      ]} />
      {tab === 'promotions' ? <PromotionsTab /> : <PriceListsTab lists={lists} />}
    </>
  );
}
