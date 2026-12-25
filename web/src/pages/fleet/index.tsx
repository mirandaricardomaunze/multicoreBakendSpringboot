/**
 * Frota — equivalente web do FleetPanel do desktop: viaturas (VehicleFormDialog), combustível (FuelOperationsCoordinator),
 * manutenção (FleetMaintenanceDialog) e manifestos de carga (FleetManifestsViewDialog / CreateFleetManifestDialog).
 */
import { useMemo, useState } from 'react';
import {
  HiOutlineTruck, HiOutlinePlus, HiOutlineArrowPath, HiOutlineChartBar, HiOutlineWrench, HiOutlineBeaker, HiOutlineClock, HiOutlineArrowsRightLeft,
} from 'react-icons/hi2';
import { Badge, Button, DataTable, KpiCard, KpiGrid, PageHeader, Select, Tabs, useTab, type Column } from '@/components/ui';
import { useApi } from '@/hooks/api';
import { fleetApi } from '@/api/modules/fleet';
import { fmtDate } from '@/lib/format';
import type { FuelType, VehicleDTO, VehicleStatus } from '@/contracts/generated';
import { FUEL_LABELS, VEHICLE_STATUS, km, kmPerL } from './shared';
import { FuelHistoryModal, FuelModal, VehicleFormModal, VehicleStatusModal } from './VehicleModals';
import { MaintenanceTab } from './MaintenanceTab';
import { ManifestsTab } from './ManifestsTab';

export default function FleetPage() {
  const [tab, setTab] = useTab('vehicles');
  const vehicles = useApi(['fleet', 'vehicles'], fleetApi.listVehicles);
  const [fuelFilter, setFuelFilter] = useState('');
  const [statusFilter, setStatusFilter] = useState('');
  const [newOpen, setNewOpen] = useState(false);
  const [fuelOpen, setFuelOpen] = useState<{ vehicleId?: number | null } | null>(null);
  const [history, setHistory] = useState<VehicleDTO | null>(null);
  const [statusFor, setStatusFor] = useState<VehicleDTO | null>(null);

  const list = useMemo(() => vehicles.data ?? [], [vehicles.data]);
  const kpis = useMemo(() => {
    const withCons = list.filter((v) => (v.averageFuelConsumptionKmPerLiter ?? 0) > 0);
    return {
      active: list.filter((v) => v.status === 'OPERATIONAL').length,
      maintenance: list.filter((v) => v.status === 'MAINTENANCE').length,
      totalKm: list.reduce((s, v) => s + (v.currentOdometerKm ?? 0), 0),
      avg: withCons.length ? withCons.reduce((s, v) => s + (v.averageFuelConsumptionKmPerLiter ?? 0), 0) / withCons.length : 0,
    };
  }, [list]);
  const rows = useMemo(() => list.filter((v) => (!fuelFilter || v.fuelType === fuelFilter) && (!statusFilter || v.status === statusFilter)), [list, fuelFilter, statusFilter]);

  const cols: Column<VehicleDTO>[] = [
    { key: 'licensePlate', header: 'Matrícula' },
    { key: 'makeModel', header: 'Marca & modelo', value: (v) => `${v.make ?? ''} ${v.model ?? ''}` },
    { key: 'manufacturingYear', header: 'Ano', wideOnly: true },
    { key: 'fuelType', header: 'Combustível', wideOnly: true, value: (v) => (v.fuelType ? FUEL_LABELS[v.fuelType] : null) },
    { key: 'currentOdometerKm', header: 'Odómetro actual', align: 'right', render: (v) => km(v.currentOdometerKm ?? 0) },
    { key: 'assignedDriverName', header: 'Condutor atribuído', wideOnly: true },
    { key: 'averageFuelConsumptionKmPerLiter', header: 'Consumo médio', wideOnly: true, align: 'right', render: (v) => kmPerL(v.averageFuelConsumptionKmPerLiter) },
    { key: 'insuranceExpiryDate', header: 'Seguro válido até', render: (v) => fmtDate(v.insuranceExpiryDate) },
    { key: 'inspectionExpiryDate', header: 'Inspecção válida até', render: (v) => fmtDate(v.inspectionExpiryDate) },
    { key: 'status', header: 'Estado', render: (v) => <Badge tone={v.status ? VEHICLE_STATUS[v.status].tone : 'slate'}>{v.status ? VEHICLE_STATUS[v.status].label : '—'}</Badge> },
    {
      key: 'actions', header: '', align: 'right', sortable: false,
      render: (v) => (
        <div className="flex justify-end gap-1" onClick={(e) => e.stopPropagation()}>
          <Button size="xs" variant="outline" icon={<HiOutlineClock />} onClick={() => setHistory(v)}>Abastecimentos</Button>
          <Button size="xs" variant="ghost" icon={<HiOutlineArrowsRightLeft />} onClick={() => setStatusFor(v)}>Estado</Button>
        </div>
      ),
    },
  ];

  return (
    <>
      <PageHeader title="Frota" subtitle="Odómetros, controlo de combustível (Km/L), manutenção e manifestos de carga" icon={<HiOutlineTruck />}
        actions={<>
          <Button variant="outline" icon={<HiOutlineArrowPath />} onClick={() => vehicles.refetch()}>Actualizar</Button>
          <Button variant="success" icon={<HiOutlineBeaker />} onClick={() => setFuelOpen({})}>Registar abastecimento</Button>
          <Button icon={<HiOutlinePlus />} onClick={() => setNewOpen(true)}>Nova viatura</Button>
        </>} />

      <KpiGrid>
        <KpiCard label="Viaturas em operação" value={`${kpis.active} Viaturas`} hint="Frota operacional activa" icon={<HiOutlineTruck />} tone="blue" />
        <KpiCard label="Quilometragem total" value={km(kpis.totalKm)} hint="Distância acumulada da frota" icon={<HiOutlineChartBar />} tone="green" />
        <KpiCard label="Média de consumo" value={kpis.avg > 0 ? kmPerL(kpis.avg) : '0,0 Km/L'} hint="Rendimento médio da frota" icon={<HiOutlineBeaker />} tone="slate" />
        <KpiCard label="Em manutenção" value={`${kpis.maintenance} Viaturas`} hint="Viaturas na oficina" icon={<HiOutlineWrench />} tone="amber" />
      </KpiGrid>

      <Tabs active={tab} onChange={setTab} tabs={[
        { id: 'vehicles', label: 'Inventário de viaturas' },
        { id: 'maintenance', label: 'Manutenção' },
        { id: 'manifests', label: 'Manifestos de carga' },
      ]} />

      {tab === 'vehicles' && (
        <DataTable columns={cols} rows={rows} loading={vehicles.isLoading} onRowClick={setHistory}
          searchPlaceholder="Pesquisar por matrícula, marca, modelo ou condutor…"
          toolbar={<>
            <Select value={fuelFilter} onChange={(e) => setFuelFilter(e.target.value)} placeholder="Todos os combustíveis"
              options={(Object.keys(FUEL_LABELS) as FuelType[]).map((k) => ({ value: k, label: FUEL_LABELS[k] }))} />
            <Select value={statusFilter} onChange={(e) => setStatusFilter(e.target.value)} placeholder="Todos os estados"
              options={(Object.keys(VEHICLE_STATUS) as VehicleStatus[]).map((k) => ({ value: k, label: VEHICLE_STATUS[k].label }))} />
          </>} />
      )}
      {tab === 'maintenance' && <MaintenanceTab vehicles={list} />}
      {tab === 'manifests' && <ManifestsTab vehicles={list} />}

      <VehicleFormModal open={newOpen} onClose={() => setNewOpen(false)} />
      <FuelModal open={!!fuelOpen} onClose={() => setFuelOpen(null)} vehicles={list} initialVehicleId={fuelOpen?.vehicleId} />
      <FuelHistoryModal vehicle={history} onClose={() => setHistory(null)} onFuel={(v) => { setHistory(null); setFuelOpen({ vehicleId: v.id }); }} />
      <VehicleStatusModal vehicle={statusFor} onClose={() => setStatusFor(null)} />
    </>
  );
}
