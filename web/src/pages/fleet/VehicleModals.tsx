/** VehicleFormDialog + FuelOperationsCoordinator (abastecimento e histórico) do desktop. */
import { useEffect, useState } from 'react';
import { Button, DataTable, FormGrid, Input, Modal, Select } from '@/components/ui';
import { useAction, useApi } from '@/hooks/api';
import { fleetApi } from '@/api/modules/fleet';
import { fmtDateTime, fmtMoney, fmtNumber } from '@/lib/format';
import type { CreateVehicleRequest, FuelType, RecordFuelLogRequest, VehicleDTO, VehicleStatus } from '@/contracts/generated';
import { FUEL_LABELS, VEHICLE_STATUS, km, kmPerL, parseNum, vehicleLabel } from './shared';

/* ───────── Nova viatura ───────── */
export function VehicleFormModal({ open, onClose }: { open: boolean; onClose: () => void }) {
  const blank = () => ({ plate: '', make: '', model: '', year: String(new Date().getFullYear()), fuel: 'DIESEL' as FuelType, odo: '0', driver: '', ins: '', insp: '' });
  const [f, setF] = useState(blank);
  const [error, setError] = useState<string | null>(null);
  useEffect(() => { if (open) { setF(blank()); setError(null); } }, [open]);

  const save = useAction((req: CreateVehicleRequest) => fleetApi.createVehicle(req), {
    success: (v) => `Viatura ${v?.licensePlate ?? f.plate.trim()} registada na frota.`, invalidate: [['fleet']], onSuccess: onClose,
  });
  const submit = () => {
    setError(null);
    if (!f.plate.trim()) return setError('A matrícula é obrigatória.');
    if (!f.make.trim()) return setError('A marca é obrigatória.');
    if (!f.model.trim()) return setError('O modelo é obrigatório.');
    const year = Number.parseInt(f.year.trim(), 10);
    if (!(year >= 1950 && year <= 2100)) return setError('Ano de fabrico inválido.');
    const odo = parseNum(f.odo);
    if (Number.isNaN(odo) || odo < 0) return setError('Odómetro não pode ser negativo.');
    save.mutate({
      licensePlate: f.plate.trim(), make: f.make.trim(), model: f.model.trim(), manufacturingYear: year, fuelType: f.fuel,
      initialOdometerKm: odo, assignedDriverName: f.driver.trim() || null, insuranceExpiryDate: f.ins || null, inspectionExpiryDate: f.insp || null,
    });
  };
  const set = (k: keyof ReturnType<typeof blank>) => (e: { target: { value: string } }) => setF({ ...f, [k]: e.target.value });

  return (
    <Modal open={open} onClose={onClose} title="Registar nova viatura"
      footer={<><Button variant="outline" onClick={onClose}>Cancelar</Button><Button loading={save.isPending} onClick={submit}>Guardar</Button></>}>
      <p className="mb-3 text-sm text-muted">Adicionar veículo ao controlo da frota empresarial.</p>
      <FormGrid>
        <Input label="Matrícula" required value={f.plate} onChange={set('plate')} />
        <Input label="Ano de fabrico" required inputMode="numeric" value={f.year} onChange={set('year')} />
        <Input label="Marca" required value={f.make} onChange={set('make')} />
        <Input label="Modelo" required value={f.model} onChange={set('model')} />
        <Select label="Tipo de combustível" required value={f.fuel} onChange={set('fuel')}
          options={(Object.keys(FUEL_LABELS) as FuelType[]).map((k) => ({ value: k, label: FUEL_LABELS[k] }))} />
        <Input label="Odómetro inicial (Km)" required inputMode="decimal" value={f.odo} onChange={set('odo')} />
        <Input label="Condutor habitual" value={f.driver} onChange={set('driver')} containerClassName="field-full" />
        <Input label="Validade do seguro" type="date" value={f.ins} onChange={set('ins')} />
        <Input label="Validade da inspecção" type="date" value={f.insp} onChange={set('insp')} />
      </FormGrid>
      {error && <p className="mt-3 text-sm text-red-600">{error}</p>}
    </Modal>
  );
}

/* ───────── Registar abastecimento ───────── */
function nowLocal() {
  const d = new Date();
  return new Date(d.getTime() - d.getTimezoneOffset() * 60000).toISOString().slice(0, 19);
}
export function FuelModal({ open, onClose, vehicles, initialVehicleId }: { open: boolean; onClose: () => void; vehicles: VehicleDTO[]; initialVehicleId?: number | null }) {
  const [vehicleId, setVehicleId] = useState('');
  const [odo, setOdo] = useState('');
  const [liters, setLiters] = useState('');
  const [price, setPrice] = useState('86.25');
  const [station, setStation] = useState('');
  const [driver, setDriver] = useState('');
  const [error, setError] = useState<string | null>(null);

  const pick = (id: string) => {
    setVehicleId(id);
    const v = vehicles.find((x) => String(x.id) === id);
    if (v) { setOdo(String(v.currentOdometerKm ?? 0)); if (v.assignedDriverName) setDriver(v.assignedDriverName); }
  };
  useEffect(() => {
    if (!open) return;
    setLiters(''); setPrice('86.25'); setStation(''); setDriver(''); setError(null);
    const first = initialVehicleId ?? vehicles[0]?.id;
    pick(first != null ? String(first) : '');
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [open]);

  const vehicle = vehicles.find((x) => String(x.id) === vehicleId);
  const save = useAction((req: RecordFuelLogRequest) => fleetApi.recordFuel(req), {
    success: () => `Abastecimento de ${liters.trim()} L da viatura ${vehicle?.licensePlate ?? ''} registado e consumo actualizado.`,
    invalidate: [['fleet']], onSuccess: onClose,
  });
  const submit = () => {
    setError(null);
    if (!vehicle) return setError('Seleccione a viatura.');
    const o = parseNum(odo);
    if (Number.isNaN(o)) return setError('Odómetro inválido.');
    if (o < (vehicle.currentOdometerKm ?? 0)) return setError(`Odómetro não pode ser inferior ao actual (${vehicle.currentOdometerKm} Km).`);
    const l = parseNum(liters);
    if (!(l > 0)) return setError('Quantidade de litros deve ser maior que zero.');
    const p = parseNum(price);
    if (!(p > 0)) return setError('Preço por litro deve ser positivo.');
    save.mutate({ vehicleId: vehicle.id, logTimestamp: nowLocal(), odometerKm: o, litersFilled: l, pricePerLiter: p, gasStationName: station.trim() || null, driverName: driver.trim() || null });
  };

  return (
    <Modal open={open} onClose={onClose} title="Registar abastecimento"
      footer={vehicles.length ? <><Button variant="outline" onClick={onClose}>Cancelar</Button><Button loading={save.isPending} onClick={submit}>Registar</Button></> : undefined}>
      {vehicles.length === 0 ? <p className="text-sm text-amber-600">Registe primeiro pelo menos uma viatura.</p> : (
        <>
          <p className="mb-3 text-sm text-muted">Apontamento de combustível e apuramento do rendimento Km/L.</p>
          <FormGrid>
            <Select label="Viatura" required value={vehicleId} onChange={(e) => pick(e.target.value)} containerClassName="field-full"
              options={vehicles.map((v) => ({ value: v.id!, label: `${vehicleLabel(v)} (Odóm: ${km(v.currentOdometerKm)})` }))} />
            <Input label="Novo odómetro (Km)" required inputMode="decimal" value={odo} onChange={(e) => setOdo(e.target.value)} />
            <Input label="Litros abastecidos" required inputMode="decimal" value={liters} onChange={(e) => setLiters(e.target.value)} />
            <Input label="Preço por litro (MT)" required inputMode="decimal" value={price} onChange={(e) => setPrice(e.target.value)} />
            <Input label="Posto de combustível" value={station} onChange={(e) => setStation(e.target.value)} />
            <Input label="Condutor / operador" value={driver} onChange={(e) => setDriver(e.target.value)} containerClassName="field-full" />
          </FormGrid>
          {parseNum(liters) > 0 && parseNum(price) > 0 && <p className="mt-3 text-sm text-slate-600 dark:text-slate-300">Custo total: <b>{fmtMoney(parseNum(liters) * parseNum(price))}</b></p>}
          {error && <p className="mt-3 text-sm text-red-600">{error}</p>}
        </>
      )}
    </Modal>
  );
}

/* ───────── Histórico de abastecimentos ───────── */
export function FuelHistoryModal({ vehicle, onClose, onFuel }: { vehicle: VehicleDTO | null; onClose: () => void; onFuel: (v: VehicleDTO) => void }) {
  const id = vehicle?.id;
  const logs = useApi(['fleet', 'fuel', id], () => fleetApi.listFuelLogs(id!), { enabled: id != null });
  return (
    <Modal open={!!vehicle} onClose={onClose} title={`Histórico de abastecimentos: ${vehicle?.licensePlate ?? ''}`} size="xl"
      footer={<><Button variant="outline" onClick={onClose}>Fechar</Button>{vehicle && <Button variant="success" onClick={() => onFuel(vehicle)}>Registar abastecimento</Button>}</>}>
      <p className="mb-3 text-sm text-muted">Registo cronológico de combustível e rendimento do motor.</p>
      <DataTable search={false} loading={logs.isLoading} rows={logs.data} columns={[
        { key: 'logTimestamp', header: 'Data/hora', render: (l) => fmtDateTime(l.logTimestamp) },
        { key: 'odometerKm', header: 'Odómetro', align: 'right', render: (l) => km(l.odometerKm) },
        { key: 'litersFilled', header: 'Litros', align: 'right', render: (l) => `${fmtNumber(l.litersFilled)} L` },
        { key: 'pricePerLiter', header: 'Preço/L', align: 'right', render: (l) => fmtMoney(l.pricePerLiter) },
        { key: 'totalCost', header: 'Custo total', align: 'right', render: (l) => fmtMoney(l.totalCost) },
        { key: 'distanceTraveledSinceLastFillKm', header: 'Distância', align: 'right', render: (l) => km(l.distanceTraveledSinceLastFillKm) },
        { key: 'consumptionRateKmPerLiter', header: 'Consumo', align: 'right', render: (l) => kmPerL(l.consumptionRateKmPerLiter) },
        { key: 'gasStationName', header: 'Posto' },
        { key: 'driverName', header: 'Condutor' },
      ]} />
    </Modal>
  );
}

/* ───────── Alterar estado da viatura ───────── */
export function VehicleStatusModal({ vehicle, onClose }: { vehicle: VehicleDTO | null; onClose: () => void }) {
  const [status, setStatus] = useState<VehicleStatus>('OPERATIONAL');
  useEffect(() => { if (vehicle) setStatus(vehicle.status ?? 'OPERATIONAL'); }, [vehicle]);
  const save = useAction((s: VehicleStatus) => fleetApi.updateStatus(vehicle!.id!, s), {
    success: 'Estado da viatura actualizado.', invalidate: [['fleet']], onSuccess: onClose,
  });
  return (
    <Modal open={!!vehicle} onClose={onClose} title={`Estado da viatura ${vehicle?.licensePlate ?? ''}`} size="sm"
      footer={<><Button variant="outline" onClick={onClose}>Cancelar</Button><Button loading={save.isPending} onClick={() => save.mutate(status)}>Guardar</Button></>}>
      <Select label="Estado" value={status} onChange={(e) => setStatus(e.target.value as VehicleStatus)}
        options={(Object.keys(VEHICLE_STATUS) as VehicleStatus[]).map((k) => ({ value: k, label: VEHICLE_STATUS[k].label }))} />
    </Modal>
  );
}
