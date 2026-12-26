/**
 * Produção — equivalente web do ManufacturingPanel do desktop:
 * KPIs, ordens de fabrico (ProductionOrderOperationsCoordinator) e fichas técnicas (BomFormDialog).
 */
import { useMemo, useState } from 'react';
import toast from 'react-hot-toast';
import {
  HiOutlineCog6Tooth, HiOutlinePlus, HiOutlineArrowPath, HiOutlineCheckCircle, HiOutlineClipboardDocumentList,
  HiOutlineCircleStack, HiOutlineWrenchScrewdriver, HiOutlinePlay, HiOutlineXMark, HiOutlineEye,
} from 'react-icons/hi2';
import {
  Badge, Button, ConfirmDialog, DataTable, DetailList, EmptyState, Input, KpiCard, KpiGrid, Modal, PageHeader, Select, Tabs, useTab,
  type Column, type Tone,
} from '@/components/ui';
import { useAction, useApi } from '@/hooks/api';
import { useSession } from '@/auth/session';
import { manufacturingApi } from '@/api/modules/manufacturing';
import { fmtDate, fmtMoney, fmtNumber } from '@/lib/format';
import type { BillOfMaterialsDTO, ProductionOrderDTO, ProductionOrderStatus } from '@/contracts/generated';
import { BomFormModal } from './BomFormModal';
import { OrderFormModal } from './OrderFormModal';

export const ORDER_STATUS: Record<ProductionOrderStatus, { label: string; tone: Tone }> = {
  DRAFT: { label: 'Rascunho', tone: 'slate' },
  PLANNED: { label: 'Planeada', tone: 'blue' },
  IN_PROGRESS: { label: 'Em produção', tone: 'amber' },
  COMPLETED: { label: 'Concluída', tone: 'green' },
  CANCELLED: { label: 'Cancelada', tone: 'red' },
};
function OrderStatus({ s }: { s?: ProductionOrderStatus | null }) {
  const m = s ? ORDER_STATUS[s] : null;
  return <Badge tone={m?.tone ?? 'slate'}>{m?.label ?? s ?? '—'}</Badge>;
}
const BOM_TYPE: Record<string, string> = { STANDARD: 'Padrão', DISASSEMBLY: 'Desmontagem', KIT: 'Kit' };

export default function ManufacturingPage() {
  const [tab, setTab] = useTab('orders');
  const companyId = useSession((s) => s.activeCompanyId);
  const orders = useApi(['manufacturing', 'orders'], manufacturingApi.listOrders);
  const boms = useApi(['manufacturing', 'boms'], manufacturingApi.listBoms);
  const products = useApi(['manufacturing', 'products'], manufacturingApi.getAllProducts);
  const warehouses = useApi(['manufacturing', 'warehouses', companyId], () => manufacturingApi.getWarehousesByCompany(companyId!), { enabled: companyId != null });

  const [statusFilter, setStatusFilter] = useState('');
  const [bomOpen, setBomOpen] = useState(false);
  const [orderOpen, setOrderOpen] = useState(false);
  const [managing, setManaging] = useState<ProductionOrderDTO | null>(null);
  const [confirm, setConfirm] = useState<'start' | 'complete' | 'cancel' | null>(null);
  const [bomView, setBomView] = useState<BillOfMaterialsDTO | null>(null);
  const [produced, setProduced] = useState('');

  const kpis = useMemo(() => {
    const list = orders.data ?? [];
    return {
      inProgress: list.filter((o) => o.status === 'IN_PROGRESS').length,
      completed: list.filter((o) => o.status === 'COMPLETED').length,
      // Only completed orders have a real cost; the others carry an estimate.
      totalCost: list.filter((o) => o.status === 'COMPLETED').reduce((s, o) => s + (o.totalProductionCost ?? 0), 0),
    };
  }, [orders.data]);

  const filtered = useMemo(
    () => (orders.data ?? []).filter((o) => !statusFilter || o.status === statusFilter),
    [orders.data, statusFilter],
  );

  const closeManage = () => { setConfirm(null); setManaging(null); };
  const opInvalidate = { invalidate: [['manufacturing']], onSuccess: closeManage };
  const start = useAction((o: ProductionOrderDTO) => manufacturingApi.startOrder(o.id!), { ...opInvalidate, success: (r) => `Ordem ${r?.orderNumber ?? ''} iniciada.` });
  const complete = useAction(({ o, qty }: { o: ProductionOrderDTO; qty: number }) => manufacturingApi.completeOrder(o.id!, qty),
    { ...opInvalidate, success: (r) => `Ordem ${r?.orderNumber ?? ''} concluída! Stock do produto acabado e CIP apurados.` });
  const cancel = useAction((o: ProductionOrderDTO) => manufacturingApi.cancelOrder(o.id!), { ...opInvalidate, success: (r) => `Ordem ${r?.orderNumber ?? ''} cancelada.` });

  const orderCols: Column<ProductionOrderDTO>[] = [
    { key: 'orderNumber', header: 'Nº Ordem' },
    { key: 'bomCode', header: 'Ficha técnica', wideOnly: true },
    { key: 'finishedProductName', header: 'Produto acabado' },
    { key: 'plannedQuantity', header: 'Qtd. planeada', align: 'right', render: (o) => fmtNumber(o.plannedQuantity) },
    { key: 'producedQuantity', header: 'Qtd. produzida', align: 'right', render: (o) => fmtNumber(o.producedQuantity) },
    { key: 'startDate', header: 'Data início', wideOnly: true, render: (o) => fmtDate(o.startDate) },
    { key: 'completionDate', header: 'Data conclusão', wideOnly: true, render: (o) => fmtDate(o.completionDate) },
    { key: 'totalProductionCost', header: 'Custo total (CIP)', align: 'right', render: (o) => fmtMoney(o.totalProductionCost) },
    { key: 'unitProductionCost', header: 'Custo unitário', wideOnly: true, align: 'right', render: (o) => fmtMoney(o.unitProductionCost) },
    { key: 'status', header: 'Estado', render: (o) => <OrderStatus s={o.status} /> },
    { key: 'actions', header: '', align: 'right', sortable: false, render: (o) => <Button size="xs" variant="outline" icon={<HiOutlineCog6Tooth />} onClick={(e) => { e.stopPropagation(); setManaging(o); }}>Gerir</Button> },
  ];

  const bomCols: Column<BillOfMaterialsDTO>[] = [
    { key: 'bomCode', header: 'Código' },
    { key: 'name', header: 'Nome' },
    { key: 'finishedProductName', header: 'Produto acabado', render: (b) => `${b.finishedProductSku ?? ''} ${b.finishedProductName ?? ''}`.trim() || '—' },
    { key: 'baseQuantity', header: 'Qtd. base', align: 'right', render: (b) => fmtNumber(b.baseQuantity) },
    { key: 'bomType', header: 'Tipo', render: (b) => (b.bomType ? BOM_TYPE[b.bomType] ?? b.bomType : '—') },
    { key: 'items', header: 'Componentes', align: 'right', value: (b) => b.items?.length ?? 0 },
    { key: 'totalEstimatedCost', header: 'Custo estimado', align: 'right', render: (b) => fmtMoney(b.totalEstimatedCost) },
    { key: 'active', header: 'Estado', render: (b) => <Badge tone={b.active ? 'green' : 'slate'}>{b.active ? 'Activa' : 'Inactiva'}</Badge> },
    { key: 'actions', header: '', align: 'right', sortable: false, render: (b) => <Button size="xs" variant="outline" icon={<HiOutlineEye />} onClick={(e) => { e.stopPropagation(); setBomView(b); }}>Ver</Button> },
  ];

  const busy = start.isPending || complete.isPending || cancel.isPending;
  const refresh = () => { orders.refetch(); boms.refetch(); products.refetch(); warehouses.refetch(); };

  return (
    <>
      <PageHeader title="Produção" subtitle="Ordens de fabrico, fichas técnicas e custo industrial (CIP)" icon={<HiOutlineWrenchScrewdriver />}
        actions={<>
          <Button variant="outline" icon={<HiOutlineArrowPath />} onClick={refresh}>Actualizar</Button>
          <Button variant="outline" icon={<HiOutlineClipboardDocumentList />} onClick={() => setBomOpen(true)}>Nova ficha (BOM)</Button>
          <Button variant="success" icon={<HiOutlinePlus />} onClick={() => setOrderOpen(true)}>Lançar ordem</Button>
        </>} />

      <KpiGrid>
        <KpiCard label="Ordens em produção" value={`${kpis.inProgress} OPs`} hint="Ordens em fabrico activo" icon={<HiOutlineCog6Tooth />} tone="blue" />
        <KpiCard label="Ordens concluídas" value={`${kpis.completed} OPs`} hint="Transformações finalizadas" icon={<HiOutlineCheckCircle />} tone="green" />
        <KpiCard label="Fichas técnicas (BOM)" value={`${boms.data?.length ?? 0} Fichas`} hint="Fórmulas de produção activas" icon={<HiOutlineClipboardDocumentList />} tone="slate" />
        <KpiCard label="Custo industrial apurado" value={fmtMoney(kpis.totalCost)} hint="Total investido em produção" icon={<HiOutlineCircleStack />} tone="amber" />
      </KpiGrid>

      <Tabs active={tab} onChange={setTab} tabs={[{ id: 'orders', label: 'Ordens de fabrico' }, { id: 'boms', label: 'Fichas técnicas (BOM)' }]} />

      {tab === 'orders' ? (
        <DataTable columns={orderCols} rows={filtered} loading={orders.isLoading} onRowClick={setManaging}
          searchPlaceholder="Pesquisar ordem por número, produto ou ficha técnica…"
          toolbar={<Select value={statusFilter} onChange={(e) => setStatusFilter(e.target.value)} placeholder="Todos os estados"
            options={(['PLANNED', 'IN_PROGRESS', 'COMPLETED', 'CANCELLED'] as const).map((s) => ({ value: s, label: ORDER_STATUS[s].label }))} />} />
      ) : (
        <DataTable columns={bomCols} rows={boms.data} loading={boms.isLoading} onRowClick={setBomView} searchPlaceholder="Pesquisar fichas técnicas…" />
      )}

      <BomFormModal open={bomOpen} onClose={() => setBomOpen(false)} products={products.data ?? []} />
      <OrderFormModal open={orderOpen} onClose={() => setOrderOpen(false)} boms={boms.data ?? []} warehouses={warehouses.data ?? []} />

      <Modal open={!!managing && !confirm} onClose={() => setManaging(null)} title={`Gerir ordem ${managing?.orderNumber ?? ''}`} size="sm">
        {managing && (
          <div className="space-y-4">
            <DetailList items={[
              ['Estado actual', <OrderStatus s={managing.status} />],
              ['Produto acabado', managing.finishedProductName],
              ['Qtd. planeada', fmtNumber(managing.plannedQuantity)],
              ['Data limite', fmtDate(managing.plannedEndDate)],
            ]} />
            <div className="grid gap-2">
              <Button icon={<HiOutlinePlay />} disabled={managing.status !== 'PLANNED'} onClick={() => setConfirm('start')}>Iniciar produção (passar a EM PRODUÇÃO)</Button>
              <Button variant="success" icon={<HiOutlineCheckCircle />} disabled={managing.status !== 'IN_PROGRESS' && managing.status !== 'PLANNED'} onClick={() => { setProduced(String(managing.plannedQuantity ?? '').replace('.', ',')); setConfirm('complete'); }}>Concluir produção e dar entrada no stock</Button>
              <Button variant="outline" icon={<HiOutlineXMark />} disabled={managing.status === 'COMPLETED' || managing.status === 'CANCELLED'} onClick={() => setConfirm('cancel')}>Cancelar ordem</Button>
            </div>
          </div>
        )}
      </Modal>

      <ConfirmDialog open={!!managing && !!confirm} onClose={() => setConfirm(null)} loading={busy}
        tone={confirm === 'cancel' ? 'danger' : confirm === 'complete' ? 'success' : 'primary'}
        title={confirm === 'start' ? 'Iniciar produção' : confirm === 'complete' ? 'Concluir produção' : 'Cancelar ordem'}
        confirmLabel={confirm === 'start' ? 'Iniciar' : confirm === 'complete' ? 'Concluir' : 'Cancelar ordem'}
        message={confirm === 'complete'
          ? `Concluir a ordem ${managing?.orderNumber}? As matérias-primas saem na proporção do que foi produzido; o stock do produto acabado e o CIP serão apurados.`
          : `Confirma ${confirm === 'start' ? 'iniciar' : 'cancelar'} a ordem ${managing?.orderNumber}?`}
        onConfirm={() => {
          if (!managing) return;
          if (confirm === 'start') start.mutate(managing);
          else if (confirm === 'complete') {
            const qty = Number(produced.trim().replace(',', '.'));
            if (!(qty > 0)) { toast.error('Indique a quantidade produzida (maior que zero).'); return; }
            complete.mutate({ o: managing, qty });
          }
          else cancel.mutate(managing);
        }}>
        {confirm === 'complete' && (
          <Input label={`Quantidade produzida (planeada: ${fmtNumber(managing?.plannedQuantity)})`} required inputMode="decimal"
            value={produced} onChange={(e) => setProduced(e.target.value)} />
        )}
      </ConfirmDialog>

      <Modal open={!!bomView} onClose={() => setBomView(null)} title={`Ficha técnica ${bomView?.bomCode ?? ''}`} size="lg">
        {bomView && <BomDetail id={bomView.id!} />}
      </Modal>
    </>
  );
}

function BomDetail({ id }: { id: number }) {
  const q = useApi(['manufacturing', 'bom', id], () => manufacturingApi.getBom(id));
  const b = q.data;
  return (
    <div className="space-y-4">
      {b && <DetailList items={[
        ['Nome', b.name],
        ['Produto acabado', `${b.finishedProductSku ?? ''} ${b.finishedProductName ?? ''}`.trim()],
        ['Quantidade base', fmtNumber(b.baseQuantity)],
        ['Tipo', b.bomType ? BOM_TYPE[b.bomType] ?? b.bomType : '—'],
        ['Mão de obra est.', fmtMoney(b.estimatedLaborCost)],
        ['Custos gerais est.', fmtMoney(b.estimatedOverheadCost)],
        ['Custo total estimado', fmtMoney(b.totalEstimatedCost)],
      ]} />}
      <DataTable search={false} loading={q.isLoading} rows={b?.items} empty={<EmptyState title="Sem componentes" />}
        columns={[
          { key: 'rawMaterialSku', header: 'SKU' },
          { key: 'rawMaterialName', header: 'Matéria-prima' },
          { key: 'requiredQuantity', header: 'Qtd. necessária', align: 'right', render: (i) => fmtNumber(i.requiredQuantity) },
          { key: 'unitOfMeasure', header: 'Unid.' },
          { key: 'scrapPercentage', header: 'Desperdício %', align: 'right', render: (i) => fmtNumber(i.scrapPercentage) },
          { key: 'estimatedUnitCost', header: 'Custo unit. est.', align: 'right', render: (i) => fmtMoney(i.estimatedUnitCost) },
        ]} />
    </div>
  );
}
