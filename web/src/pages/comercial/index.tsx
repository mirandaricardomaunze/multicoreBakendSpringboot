/**
 * Vendas & Faturação — equivalente web do ComercialPanel do desktop.
 * Separadores pela ordem do ciclo comercial: Cotações, Faturação, Pedidos & Separação e (excepto vendedor)
 * Recibos, Guias, Notas de Crédito, Notas de Débito e Movimentos (o item "Movimentos" do menu abre ?tab=movimentos).
 */
import { useEffect } from 'react';
import { useLocation } from 'react-router-dom';
import {
  HiOutlineClipboardDocumentList, HiOutlineDocumentText, HiOutlineDocumentCurrencyDollar, HiOutlineClipboardDocumentCheck, HiOutlineReceiptPercent,
  HiOutlineTruck, HiOutlineArrowUturnLeft, HiOutlinePlusCircle, HiOutlineArrowsRightLeft,
} from 'react-icons/hi2';
import { PageHeader, Tabs, useTab, type TabItem } from '@/components/ui';
import { useCommercialLookups, useIsSeller } from './shared';
import QuotationsTab from './QuotationsTab';
import InvoicesTab from './InvoicesTab';
import OrdersTab from './OrdersTab';
import ReceiptsTab from './ReceiptsTab';
import DeliveryGuidesTab from './DeliveryGuidesTab';
import { CreditNotesTab, DebitNotesTab } from './NotesTabs';
import MovementsTab from './MovementsTab';

export default function ComercialPage() {
  const seller = useIsSeller();
  const lookups = useCommercialLookups();
  const [tab, setTab] = useTab('faturacao');
  const location = useLocation();

  // O menu "Movimentos" navega para /comercial?tab=movimentos sem desmontar a página: seguir o URL.
  useEffect(() => {
    const t = new URLSearchParams(location.search).get('tab');
    if (t && t !== tab) setTab(t);
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [location.search]);

  const tabs: TabItem[] = [
    { id: 'cotacoes', label: 'Cotações', icon: <HiOutlineDocumentText /> },
    { id: 'faturacao', label: 'Faturação', icon: <HiOutlineDocumentCurrencyDollar /> },
    { id: 'pedidos', label: 'Pedidos & Separação', icon: <HiOutlineClipboardDocumentCheck /> },
    // 2026-12-31: a seller issues delivery guides, so the Guias tab is theirs too.
    { id: 'guias', label: 'Guias', icon: <HiOutlineTruck /> },
    ...(seller ? [] : [
      { id: 'recibos', label: 'Recibos', icon: <HiOutlineReceiptPercent /> },
      { id: 'notas-credito', label: 'Notas de Crédito', icon: <HiOutlineArrowUturnLeft /> },
      { id: 'notas-debito', label: 'Notas de Débito', icon: <HiOutlinePlusCircle /> },
      { id: 'movimentos', label: 'Movimentos', icon: <HiOutlineArrowsRightLeft /> },
    ]),
  ];
  const active = tabs.some((t) => t.id === tab) ? tab : 'faturacao';

  return (
    <>
      <PageHeader title={active === 'movimentos' ? 'Movimentos' : 'Vendas & Faturação'} subtitle={active === 'movimentos' ? 'Todos os documentos comerciais, com artigo, armazém e valor' : 'Cotações, faturas, pedidos, recibos, guias, notas e movimentos comerciais'}
        icon={<HiOutlineClipboardDocumentList />} />
      <Tabs tabs={tabs} active={active} onChange={setTab} />
      {active === 'cotacoes' && <QuotationsTab lookups={lookups} />}
      {active === 'faturacao' && <InvoicesTab lookups={lookups} />}
      {active === 'pedidos' && <OrdersTab lookups={lookups} />}
      {active === 'recibos' && <ReceiptsTab />}
      {active === 'guias' && <DeliveryGuidesTab lookups={lookups} />}
      {active === 'notas-credito' && <CreditNotesTab lookups={lookups} />}
      {active === 'notas-debito' && <DebitNotesTab />}
      {active === 'movimentos' && <MovementsTab lookups={lookups} />}
    </>
  );
}
