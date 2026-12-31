/**
 * Stock — equivalente web do StockPanel do desktop: Níveis de Stock, Alertas, Lotes & Validades, Movimentos, Transferências,
 * Quebras & Desperdício, Inventário Físico e Granel. Inclui o trancamento de stock (StockLockCoordinator).
 */
import { useState } from 'react';
import {
  HiOutlineArchiveBox, HiOutlineArrowPath, HiOutlineCalendarDays, HiOutlineClipboardDocumentCheck, HiOutlineClipboardDocumentList, HiOutlineCube,
  HiOutlineExclamationTriangle, HiOutlineLockClosed, HiOutlineLockOpen, HiOutlineTrash, HiOutlineTruck, HiOutlineSquares2X2,
} from 'react-icons/hi2';
import { useQueryClient } from '@tanstack/react-query';
import { Button, ConfirmDialog, PageHeader, Tabs, useTab } from '@/components/ui';
import { useAction, useCompanyKey } from '@/hooks/api';
import { inventoryApi } from '@/api/modules/inventory';
import LevelsTab from './LevelsTab';
import { AlertsTab, BatchesTab, MovementsTab } from './TraceTabs';
import TransfersTab from './TransfersTab';
import WasteTab from './WasteTab';
import PhysicalInventoryTab from './PhysicalInventoryTab';
import BulkTab from './BulkTab';
import { useCompanyId, useStockLock } from './components';
import { useIsSeller } from '@/hooks/useAccess';

/** A seller sees stock levels and creates transfers (decision 2026-12-31); the rest of the stock control is management's. */
const SELLER_TABS = ['niveis', 'transferencias'];

const TABS = [
  { id: 'niveis', label: 'Níveis de Stock', icon: <HiOutlineCube /> },
  { id: 'alertas', label: 'Alertas', icon: <HiOutlineExclamationTriangle /> },
  { id: 'lotes', label: 'Lotes & Validades', icon: <HiOutlineCalendarDays /> },
  { id: 'movimentos', label: 'Movimentos & Rastreabilidade', icon: <HiOutlineClipboardDocumentList /> },
  { id: 'transferencias', label: 'Transferências entre Armazéns', icon: <HiOutlineTruck /> },
  { id: 'quebras', label: 'Quebras & Desperdício', icon: <HiOutlineTrash /> },
  { id: 'inventario', label: 'Inventário Físico', icon: <HiOutlineClipboardDocumentCheck /> },
  { id: 'granel', label: 'Granel', icon: <HiOutlineSquares2X2 /> },
];

export default function StockPage() {
  const [chosen, setTab] = useTab('niveis');
  const seller = useIsSeller();
  const tabs = seller ? TABS.filter((t) => SELLER_TABS.includes(t.id)) : TABS;
  const tab = tabs.some((t) => t.id === chosen) ? chosen : 'niveis';
  const companyId = useCompanyId();
  const lock = useStockLock();
  const qc = useQueryClient();
  const company = useCompanyKey();
  const [confirmLock, setConfirmLock] = useState(false);
  const toggle = useAction(() => inventoryApi.setStockCountLocked(companyId, !lock.locked), {
    success: lock.locked ? 'Stock destrancado.' : 'Stock trancado.', invalidate: [['inventory'], ['stock']], onSuccess: () => setConfirmLock(false),
  });
  const refresh = () => { ['inventory', 'stock'].forEach((k) => qc.invalidateQueries({ queryKey: [company, k] })); };
  return (
    <>
      <PageHeader title="Controlo de Stock" subtitle="Artigos, saldos por armazém, lotes, movimentos, transferências e inventário" icon={<HiOutlineArchiveBox />}
        actions={<>
          {lock.admin && <Button variant="outline" icon={lock.locked ? <HiOutlineLockOpen /> : <HiOutlineLockClosed />} onClick={() => setConfirmLock(true)}>{lock.locked ? 'Destrancar Stock' : 'Trancar Stock'}</Button>}
          <Button variant="outline" icon={<HiOutlineArrowPath />} onClick={refresh}>Actualizar</Button>
        </>} />
      {lock.locked && (
        <div className="mb-4 flex items-center gap-2 rounded-lg border border-amber-200 bg-amber-50 px-3 py-2 text-sm text-amber-800 dark:border-amber-900 dark:bg-amber-950/30 dark:text-amber-200">
          <HiOutlineLockClosed />
          {lock.admin ? 'Stock trancado — os funcionários não veem quantidades. Como administrador, vê tudo.' : 'Stock trancado — quantidades visíveis apenas para administradores.'}
        </div>
      )}
      <Tabs tabs={tabs} active={tab} onChange={setTab} />
      {tab === 'niveis' && <LevelsTab />}
      {tab === 'alertas' && <AlertsTab />}
      {tab === 'lotes' && <BatchesTab />}
      {tab === 'movimentos' && <MovementsTab />}
      {tab === 'transferencias' && <TransfersTab />}
      {tab === 'quebras' && <WasteTab />}
      {tab === 'inventario' && <PhysicalInventoryTab />}
      {tab === 'granel' && <BulkTab />}
      <ConfirmDialog open={confirmLock} onClose={() => setConfirmLock(false)} tone={lock.locked ? 'success' : 'danger'} loading={toggle.isPending}
        title={lock.locked ? 'Destrancar Stock' : 'Trancar Stock'} confirmLabel={lock.locked ? 'Destrancar' : 'Trancar'}
        message={lock.locked ? 'Os funcionários voltam a ver as quantidades em stock.' : 'As quantidades em stock ficam ocultas para quem não é administrador (ex.: durante a contagem).'}
        onConfirm={() => toggle.mutate()} />
    </>
  );
}
