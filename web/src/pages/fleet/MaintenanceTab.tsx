/** Frota › Manutenção — equivalente ao FleetMaintenanceDialog (revisões, plano e histórico com custos). */
import { useEffect, useState } from 'react';
import { HiOutlineAdjustmentsHorizontal, HiOutlinePlus } from 'react-icons/hi2';
import { Badge, Button, DataTable, FormGrid, Input, Modal, Select, Tabs, type Column } from '@/components/ui';
import { useAction, useApi } from '@/hooks/api';
import { fleetApi } from '@/api/modules/fleet';
import { fmtDate, fmtMoney, fmtNumber, today } from '@/lib/format';
import type {
  MaintenanceType, RecordMaintenanceRequest, UpdateServicePlanRequest, VehicleDTO, VehicleMaintenanceDTO, VehicleServiceStatusDTO,
} from '@/contracts/generated';
import { MAINTENANCE_LABELS, parseNum, vehicleLabel } from './shared';

const SERVICE_TONE: Record<string, 'red' | 'amber' | 'green'> = { OVERDUE: 'red', DUE_SOON: 'amber', OK: 'green' };
const kmTxt = (v: number | null | undefined) => (v == null ? '—' : fmtNumber(v));
function plan(kmI?: number | null, days?: number | null) {
  if (kmI == null && days == null) return 'Sem plano';
  return `${kmI == null ? '' : `${fmtNumber(kmI)} km`}${kmI != null && days != null ? ' / ' : ''}${days == null ? '' : `${days} dias`}`;
}

export function MaintenanceTab({ vehicles }: { vehicles: VehicleDTO[] }) {
  const [sub, setSub] = useState('status');
  const statuses = useApi(['fleet', 'service-status'], fleetApi.serviceStatus);
  const history = useApi(['fleet', 'maintenance'], fleetApi.listMaintenance);
  const [recordOpen, setRecordOpen] = useState(false);
  const [planFor, setPlanFor] = useState<VehicleServiceStatusDTO | null>(null);

  const statusCols: Column<VehicleServiceStatusDTO>[] = [
    { key: 'licensePlate', header: 'Matrícula' },
    { key: 'vehicleName', header: 'Viatura', wideOnly: true },
    { key: 'plan', header: 'Plano', value: (s) => plan(s.intervalKm, s.intervalDays) },
    { key: 'lastServiceDate', header: 'Última revisão', wideOnly: true, render: (s) => fmtDate(s.lastServiceDate) },
    { key: 'currentOdometerKm', header: 'Km actuais', wideOnly: true, align: 'right', render: (s) => kmTxt(s.currentOdometerKm) },
    { key: 'nextServiceKm', header: 'Próxima (km)', align: 'right', render: (s) => kmTxt(s.nextServiceKm) },
    { key: 'kmRemaining', header: 'Faltam (km)', align: 'right', render: (s) => kmTxt(s.kmRemaining) },
    { key: 'nextServiceDate', header: 'Próxima (data)', render: (s) => fmtDate(s.nextServiceDate) },
    { key: 'daysRemaining', header: 'Faltam (dias)', align: 'right', render: (s) => s.daysRemaining ?? '—' },
    { key: 'statusLabel', header: 'Estado', render: (s) => <Badge tone={SERVICE_TONE[s.status ?? ''] ?? 'slate'}>{s.statusLabel ?? s.status ?? '—'}</Badge> },
    { key: 'actions', header: '', align: 'right', sortable: false, render: (s) => <Button size="xs" variant="outline" icon={<HiOutlineAdjustmentsHorizontal />} onClick={(e) => { e.stopPropagation(); setPlanFor(s); }}>Plano de revisão</Button> },
  ];
  const historyCols: Column<VehicleMaintenanceDTO>[] = [
    { key: 'serviceDate', header: 'Data', render: (m) => fmtDate(m.serviceDate) },
    { key: 'licensePlate', header: 'Matrícula' },
    { key: 'typeLabel', header: 'Tipo', value: (m) => m.typeLabel ?? (m.type ? MAINTENANCE_LABELS[m.type] : null) },
    { key: 'odometerKm', header: 'Km', align: 'right', render: (m) => kmTxt(m.odometerKm) },
    { key: 'workshop', header: 'Oficina' },
    { key: 'description', header: 'Descrição' },
    { key: 'cost', header: 'Custo', align: 'right', render: (m) => fmtMoney(m.cost) },
    { key: 'createdBy', header: 'Registado por' },
  ];

  const recordBtn = <Button variant="success" icon={<HiOutlinePlus />} onClick={() => setRecordOpen(true)}>Registar manutenção</Button>;
  return (
    <>
      <p className="mb-3 text-sm text-muted">Revisões por quilómetros e por tempo (alerta a 500 km ou 15 dias), e o histórico com os custos.</p>
      <Tabs active={sub} onChange={setSub} tabs={[{ id: 'status', label: 'Revisões' }, { id: 'history', label: 'Histórico' }]} />
      {sub === 'status'
        ? <DataTable columns={statusCols} rows={statuses.data} loading={statuses.isLoading} onRowClick={setPlanFor} toolbar={recordBtn} />
        : <DataTable columns={historyCols} rows={history.data} loading={history.isLoading} toolbar={recordBtn} />}
      <RecordMaintenanceModal open={recordOpen} onClose={() => setRecordOpen(false)} vehicles={vehicles} />
      <ServicePlanModal status={planFor} onClose={() => setPlanFor(null)} />
    </>
  );
}

function RecordMaintenanceModal({ open, onClose, vehicles }: { open: boolean; onClose: () => void; vehicles: VehicleDTO[] }) {
  const [vehicleId, setVehicleId] = useState('');
  const [type, setType] = useState<MaintenanceType>('SERVICE');
  const [date, setDate] = useState(today());
  const [odo, setOdo] = useState('');
  const [workshop, setWorkshop] = useState('');
  const [description, setDescription] = useState('');
  const [cost, setCost] = useState('');
  const [error, setError] = useState<string | null>(null);

  const pick = (id: string) => {
    setVehicleId(id);
    const v = vehicles.find((x) => String(x.id) === id);
    setOdo(v?.currentOdometerKm == null ? '' : String(v.currentOdometerKm));
  };
  useEffect(() => {
    if (!open) return;
    setType('SERVICE'); setDate(today()); setWorkshop(''); setDescription(''); setCost(''); setError(null);
    pick(vehicles[0]?.id != null ? String(vehicles[0].id) : '');
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [open]);

  const save = useAction((req: RecordMaintenanceRequest) => fleetApi.recordMaintenance(req), {
    success: 'Manutenção registada.', invalidate: [['fleet']], onSuccess: onClose,
  });
  const submit = () => {
    setError(null);
    if (!vehicleId) return setError('Seleccione a viatura.');
    const o = parseNum(odo);
    if (Number.isNaN(o)) return setError('Indique os quilómetros em número.');
    const c = cost.trim() ? parseNum(cost) : 0;
    if (Number.isNaN(c)) return setError('Indique o custo em número.');
    save.mutate({ vehicleId: Number(vehicleId), type, serviceDate: date || null, odometerKm: o, workshop, description, cost: c });
  };

  return (
    <Modal open={open} onClose={onClose} title="Registar manutenção"
      footer={vehicles.length ? <><Button variant="outline" onClick={onClose}>Cancelar</Button><Button loading={save.isPending} onClick={submit}>Registar</Button></> : undefined}>
      {vehicles.length === 0 ? <p className="text-sm text-amber-600">Registe primeiro uma viatura.</p> : (
        <>
          <p className="mb-3 text-sm text-muted">O custo é lançado na contabilidade como gasto da frota, pago pela Caixa. Uma revisão reinicia a contagem.</p>
          <FormGrid>
            <Select label="Viatura" required value={vehicleId} onChange={(e) => pick(e.target.value)} containerClassName="field-full"
              options={vehicles.map((v) => ({ value: v.id!, label: vehicleLabel(v) }))} />
            <Select label="Tipo" value={type} onChange={(e) => setType(e.target.value as MaintenanceType)}
              options={(Object.keys(MAINTENANCE_LABELS) as MaintenanceType[]).map((k) => ({ value: k, label: MAINTENANCE_LABELS[k] }))} />
            <Input label="Data" type="date" value={date} onChange={(e) => setDate(e.target.value)} />
            <Input label="Quilómetros" inputMode="decimal" value={odo} onChange={(e) => setOdo(e.target.value)} />
            <Input label="Oficina" value={workshop} onChange={(e) => setWorkshop(e.target.value)} />
            <Input label="Trabalho feito" value={description} onChange={(e) => setDescription(e.target.value)} containerClassName="field-full" />
            <Input label="Custo (MT)" inputMode="decimal" value={cost} onChange={(e) => setCost(e.target.value)} />
          </FormGrid>
          {error && <p className="mt-3 text-sm text-red-600">{error}</p>}
        </>
      )}
    </Modal>
  );
}

function ServicePlanModal({ status, onClose }: { status: VehicleServiceStatusDTO | null; onClose: () => void }) {
  const [kmI, setKm] = useState('');
  const [days, setDays] = useState('');
  const [error, setError] = useState<string | null>(null);
  useEffect(() => {
    if (!status) return;
    setKm(status.intervalKm == null ? '' : String(status.intervalKm));
    setDays(status.intervalDays == null ? '' : String(status.intervalDays));
    setError(null);
  }, [status]);
  const save = useAction((req: UpdateServicePlanRequest) => fleetApi.setServicePlan(status!.vehicleId!, req), {
    success: 'Plano de revisão guardado.', invalidate: [['fleet']], onSuccess: onClose,
  });
  const int = (s: string): number | null | undefined => {
    if (!s.trim()) return null;
    const n = Number(s.trim().replace(/\./g, ''));
    return Number.isInteger(n) ? n : undefined;
  };
  const submit = () => {
    const k = int(kmI), d = int(days);
    if (k === undefined) return setError('Indique o intervalo em km em número inteiro.');
    if (d === undefined) return setError('Indique o intervalo em dias em número inteiro.');
    save.mutate({ intervalKm: k, intervalDays: d });
  };
  return (
    <Modal open={!!status} onClose={onClose} title={`Plano de revisão — ${status?.licensePlate ?? ''}`} size="sm"
      footer={<><Button variant="outline" onClick={onClose}>Cancelar</Button><Button loading={save.isPending} onClick={submit}>Guardar plano</Button></>}>
      <p className="mb-3 text-sm text-muted">Revisão a cada X km e/ou a cada Y dias. Deixe os dois vazios para tirar o plano.</p>
      <FormGrid>
        <Input label="A cada (km)" inputMode="numeric" value={kmI} onChange={(e) => setKm(e.target.value)} />
        <Input label="A cada (dias)" inputMode="numeric" value={days} onChange={(e) => setDays(e.target.value)} />
      </FormGrid>
      {error && <p className="mt-3 text-sm text-red-600">{error}</p>}
    </Modal>
  );
}
