/**
 * Compras — equivalente web do ComprasPanel do desktop (separadores: Faturas de Compra, Reposição, Encomendas a Fornecedor,
 * Contas a Pagar, Divergências e Devoluções, Fornecedores, Negócios, Conta Corrente e Custos de Importação).
 */
import { useCallback, useState } from 'react';
import {
  HiOutlineBriefcase, HiOutlineClipboardDocumentList, HiOutlineDocumentText, HiOutlineExclamationTriangle, HiOutlineGlobeAlt,
  HiOutlineReceiptPercent, HiOutlineShoppingCart, HiOutlineTruck, HiOutlineBanknotes, HiOutlineArrowPath,
} from 'react-icons/hi2';
import { useQueryClient } from '@tanstack/react-query';
import { Button, PageHeader, Tabs, useTab } from '@/components/ui';
import { useCompanyKey } from '@/hooks/api';
import InvoicesTab from './InvoicesTab';
import OrdersTab, { type OrderPrefill } from './OrdersTab';
import { IssuesTab, PayablesTab, ReorderTab, StatementTab } from './FinanceTabs';
import { BusinessUnitsTab, LandedCostTab, SuppliersTab } from './MasterDataTabs';

const TABS = [
  { id: 'faturas', label: 'Faturas de Compra (V/FT)', icon: <HiOutlineReceiptPercent /> },
  { id: 'reposicao', label: 'Reposição', icon: <HiOutlineShoppingCart /> },
  { id: 'encomendas', label: 'Encomendas a Fornecedor (EC-F)', icon: <HiOutlineClipboardDocumentList /> },
  { id: 'pagar', label: 'Contas a Pagar', icon: <HiOutlineBanknotes /> },
  { id: 'divergencias', label: 'Divergências e Devoluções', icon: <HiOutlineExclamationTriangle /> },
  { id: 'fornecedores', label: 'Gestão de Fornecedores', icon: <HiOutlineTruck /> },
  { id: 'negocios', label: 'Gestão de Negócios', icon: <HiOutlineBriefcase /> },
  { id: 'extracto', label: 'Conta Corrente & Reconciliação', icon: <HiOutlineDocumentText /> },
  { id: 'importacao', label: 'Custos de Importação', icon: <HiOutlineGlobeAlt /> },
];

export default function ComprasPage() {
  const [tab, setTab] = useTab('faturas');
  const [prefill, setPrefill] = useState<OrderPrefill | null>(null);
  const qc = useQueryClient();
  const company = useCompanyKey();
  const clearPrefill = useCallback(() => setPrefill(null), []);
  const orderFromSuggestion = (p: OrderPrefill) => { setPrefill(p); setTab('encomendas'); };
  return (
    <>
      <PageHeader title="Compras" subtitle="Fornecedores, encomendas, faturas de compra e contas a pagar" icon={<HiOutlineShoppingCart />}
        actions={<Button variant="outline" icon={<HiOutlineArrowPath />} onClick={() => qc.invalidateQueries({ queryKey: [company, 'purchases'] })}>Actualizar</Button>} />
      <Tabs tabs={TABS} active={tab} onChange={setTab} />
      {tab === 'faturas' && <InvoicesTab />}
      {tab === 'reposicao' && <ReorderTab onOrder={orderFromSuggestion} />}
      {tab === 'encomendas' && <OrdersTab prefill={prefill} onPrefillUsed={clearPrefill} />}
      {tab === 'pagar' && <PayablesTab />}
      {tab === 'divergencias' && <IssuesTab />}
      {tab === 'fornecedores' && <SuppliersTab />}
      {tab === 'negocios' && <BusinessUnitsTab />}
      {tab === 'extracto' && <StatementTab />}
      {tab === 'importacao' && <LandedCostTab />}
    </>
  );
}
