/** Armazéns — equivalente web do StockWarehousesPanel + WarehouseFormDialog + StockWarehouse*Coordinator do desktop. */
import { useState } from 'react';
import { HiOutlineBuildingStorefront, HiOutlineCircleStack, HiOutlineCurrencyDollar, HiOutlineGlobeAlt, HiOutlinePencil, HiOutlinePlus } from 'react-icons/hi2';
import { Badge, Button, Checkbox, ConfirmDialog, DataTable, Input, KpiCard, KpiGrid, Modal, PageHeader, Select, type Column } from '@/components/ui';
import { useAction, useApi } from '@/hooks/api';
import { warehousesApi } from '@/api/modules/warehouses';
import { inventoryApi } from '@/api/modules/inventory';
import type { WarehouseDTO, WarehouseType } from '@/contracts/generated';
import { fmtMoney, fmtNumber } from '@/lib/format';
import { WAREHOUSE_TYPE_LABELS, toNum, useCompanyId } from '@/components/domain/inventory';
import { useIsManager } from '@/hooks/useAccess';

export default function ArmazensPage() {
  const companyId = useCompanyId();
  const q = useApi(['inventory', 'warehouses', 'all'], () => warehousesApi.getAllWarehousesByCompany(companyId), { enabled: companyId > 0 });
  // At cost, computed by the server like the trial balance; a cashier does not see cost (it reveals margins).
  const canSeeCost = useIsManager();
  const valuation = useApi(['inventory', 'valuation'], () => inventoryApi.getValuation(companyId), { enabled: companyId > 0 && canSeeCost });
  const [type, setType] = useState('');
  const [status, setStatus] = useState('');
  const [editing, setEditing] = useState<WarehouseDTO | null | undefined>(undefined);
  const [toggle, setToggle] = useState<WarehouseDTO | null>(null);
  const setActive = useAction((w: WarehouseDTO) => warehousesApi.setWarehouseActive(w.id!, !w.active), {
    success: (w) => `Armazém «${w.name}» ${w.active ? 'activado' : 'desactivado'}.`, invalidate: [['inventory']], onSuccess: () => setToggle(null),
  });
  const list = q.data ?? [];
  const active = list.filter((w) => w.active);
  const capacity = active.reduce((a, w) => a + (w.capacity ?? 0), 0);
  const sales = active.filter((w) => w.allowsSales).length;
  const types = new Set(active.map((w) => w.type).filter(Boolean)).size;
  const rows = list.filter((w) => (!type || w.type === type) && (!status || (status === 'A') === w.active));

  const columns: Column<WarehouseDTO>[] = [
    { key: 'name', header: 'Nome' }, { key: 'warehouseNumber', header: 'Nº' },
    { key: 'type', header: 'Tipo', value: (w) => (w.type ? WAREHOUSE_TYPE_LABELS[w.type] : '—') },
    { key: 'capacity', header: 'Capacidade', align: 'right', render: (w) => (w.capacity != null ? fmtNumber(w.capacity) : '—') },
    { key: 'location', header: 'Localização' }, { key: 'manager', header: 'Responsável' }, { key: 'phone', header: 'Telefone' },
    { key: 'allowsSales', header: 'Vendas', value: (w) => (w.allowsSales ? 'Sim' : 'Não') },
    { key: 'active', header: 'Estado', render: (w) => <Badge tone={w.active ? 'green' : 'slate'}>{w.active ? 'Activo' : 'Inactivo'}</Badge> },
    { key: 'a', header: '', align: 'right', sortable: false, render: (w) => (
      <div className="flex justify-end gap-1">
        <Button size="xs" variant="outline" icon={<HiOutlinePencil />} onClick={() => setEditing(w)}>Editar</Button>
        <Button size="xs" variant={w.active ? 'ghost' : 'success'} onClick={() => setToggle(w)}>{w.active ? 'Desactivar' : 'Activar'}</Button>
      </div>
    ) },
  ];
  return (
    <>
      <PageHeader title="Armazéns" subtitle="Lojas, depósitos e centros de distribuição" icon={<HiOutlineBuildingStorefront />}
        actions={<Button variant="success" icon={<HiOutlinePlus />} onClick={() => setEditing(null)}>Novo Armazém</Button>} />
      <KpiGrid>
        <KpiCard label="Armazéns Activos" value={active.length} hint={`${sales} loja(s) POS · ${active.length - sales} depósito(s)`} tone="blue" icon={<HiOutlineBuildingStorefront />} />
        <KpiCard label="Capacidade Instalada" value={capacity > 0 ? `${fmtNumber(capacity)} un` : '—'} hint="Capacidade máxima de armazenagem" tone="slate" icon={<HiOutlineCircleStack />} />
        {canSeeCost && <KpiCard label="Valor em Armazém (ao custo)" value={valuation.data ? fmtMoney(valuation.data.totalAtCost) : '—'} hint="Ao preço de compra médio, como no balancete" tone="green" icon={<HiOutlineCurrencyDollar />} />}
        <KpiCard label="Rede de Distribuição" value={`${types} ${types === 1 ? 'Tipo' : 'Tipos'}`} hint="Lojas, depósitos e centros de distribuição" tone="blue" icon={<HiOutlineGlobeAlt />} />
      </KpiGrid>
      <DataTable columns={columns} rows={rows} loading={q.isLoading} searchPlaceholder="Nome, nº, localização ou responsável…"
        toolbar={<>
          <Select value={type} onChange={(e) => setType(e.target.value)} placeholder="Todos os tipos" options={Object.entries(WAREHOUSE_TYPE_LABELS).map(([v, l]) => ({ value: v, label: l }))} />
          <Select value={status} onChange={(e) => setStatus(e.target.value)} placeholder="Todos os estados" options={[{ value: 'A', label: 'Activo' }, { value: 'I', label: 'Inactivo' }]} />
        </>} />
      {editing !== undefined && <WarehouseForm existing={editing} onClose={() => setEditing(undefined)} />}
      <ConfirmDialog open={!!toggle} onClose={() => setToggle(null)} loading={setActive.isPending} tone={toggle?.active ? 'danger' : 'success'}
        title={toggle?.active ? 'Desactivar armazém' : 'Activar armazém'} message={`Confirma ${toggle?.active ? 'desactivar' : 'activar'} o armazém «${toggle?.name}»?`}
        onConfirm={() => toggle && setActive.mutate(toggle)} />
    </>
  );
}

function WarehouseForm({ existing, onClose }: { existing: WarehouseDTO | null; onClose: () => void }) {
  const companyId = useCompanyId();
  const [f, setF] = useState({
    name: existing?.name ?? '', number: existing?.warehouseNumber ?? '', type: (existing?.type ?? 'STORE') as WarehouseType,
    capacity: existing?.capacity != null ? String(existing.capacity) : '', location: existing?.location ?? '',
    manager: existing?.manager ?? '', phone: existing?.phone ?? '', allowsSales: existing ? existing.allowsSales : true,
  });
  const save = useAction(() => {
    const name = f.name.trim(), number = f.number.trim();
    if (!name || !number) throw new Error('Nome e número do armazém são obrigatórios.');
    let capacity: number | null = null;
    if (f.capacity.trim()) {
      capacity = toNum(f.capacity);
      if (capacity == null) throw new Error('A capacidade deve ser um valor numérico.');
      if (capacity < 0) throw new Error('A capacidade deve ser zero ou superior.');
    }
    const common = { name, warehouseNumber: number, capacity, location: f.location.trim() || null, type: f.type, allowsSales: f.allowsSales, manager: f.manager.trim() || null, phone: f.phone.trim() || null };
    return existing ? warehousesApi.updateWarehouse(existing.id!, common) : warehousesApi.createWarehouse({ ...common, companyId });
  }, { success: `Armazém «${f.name.trim()}» ${existing ? 'actualizado' : 'criado'}.`, invalidate: [['inventory']], onSuccess: onClose });
  const set = (k: 'name' | 'number' | 'capacity' | 'location' | 'manager' | 'phone') => (e: { target: { value: string } }) => setF({ ...f, [k]: e.target.value });
  return (
    <Modal open onClose={onClose} title={existing ? 'Editar Armazém' : 'Criar Novo Armazém'} size="sm"
      footer={<><Button variant="outline" onClick={onClose}>Cancelar</Button><Button loading={save.isPending} onClick={() => save.mutate()}>Guardar</Button></>}>
      <p className="mb-3 text-sm text-muted">{existing ? 'Actualize os dados do local.' : 'Registe um novo local de stock.'}</p>
      <div className="form-flow">
        <Input label="Nome do Armazém" required value={f.name} onChange={set('name')} />
        <Input label="Número do Armazém" required value={f.number} onChange={set('number')} />
        <Select label="Tipo" value={f.type} onChange={(e) => setF({ ...f, type: e.target.value as WarehouseType })} options={Object.entries(WAREHOUSE_TYPE_LABELS).map(([v, l]) => ({ value: v, label: l }))} />
        <Input label="Capacidade" inputMode="decimal" value={f.capacity} onChange={set('capacity')} />
        <Input label="Localização / Endereço" value={f.location} onChange={set('location')} />
        <Input label="Responsável" value={f.manager} onChange={set('manager')} />
        <Input label="Telefone" value={f.phone} onChange={set('phone')} />
        <Checkbox label="Permite vendas ao balcão (POS)" checked={f.allowsSales} onChange={(v) => setF({ ...f, allowsSales: v })} />
      </div>
    </Modal>
  );
}
