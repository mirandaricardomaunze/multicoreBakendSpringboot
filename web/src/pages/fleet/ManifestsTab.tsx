/** Manifestos de carga — FleetManifestsViewDialog + CreateFleetManifestDialog do desktop. */
import { useEffect, useMemo, useState } from 'react';
import { HiOutlineCheckCircle, HiOutlinePlus, HiOutlinePrinter } from 'react-icons/hi2';
import toast from 'react-hot-toast';
import {
  Badge, Button, Checkbox, ConfirmDialog, DataTable, FormGrid, Input, Loading, Modal, Select, type Column,
} from '@/components/ui';
import { useAction, useApi } from '@/hooks/api';
import { fleetApi } from '@/api/modules/fleet';
import { errorText, openBlob } from '@/api/http';
import { fmtDate, fmtDateTime, fmtMoney, fmtNumber } from '@/lib/format';
import type { CreateFleetManifestRequest, DeliveryGuideDTO, FleetManifestDTO, VehicleDTO } from '@/contracts/generated';
import { MANIFEST_STATUS } from './shared';

const print = (id: number) => openBlob(fleetApi.printManifest(id)).catch((e) => toast.error(errorText(e)));

export function ManifestsTab({ vehicles }: { vehicles: VehicleDTO[] }) {
  const list = useApi(['fleet', 'manifests'], fleetApi.listManifests);
  const [statusFilter, setStatusFilter] = useState('');
  const [createOpen, setCreateOpen] = useState(false);
  const [completing, setCompleting] = useState<FleetManifestDTO | null>(null);
  const [viewing, setViewing] = useState<FleetManifestDTO | null>(null);

  const complete = useAction((m: FleetManifestDTO) => fleetApi.updateManifestStatus(m.id!, 'COMPLETED'), {
    success: 'Rota concluída com sucesso.', invalidate: [['fleet', 'manifests']], onSuccess: () => setCompleting(null),
  });

  const rows = useMemo(() => (list.data ?? []).filter((m) => !statusFilter || m.status === statusFilter), [list.data, statusFilter]);
  const cols: Column<FleetManifestDTO>[] = [
    { key: 'manifestNumber', header: 'Nº manifesto' },
    { key: 'manifestDate', header: 'Data / hora', render: (m) => fmtDateTime(m.manifestDate) },
    { key: 'vehiclePlate', header: 'Viatura' },
    { key: 'driverName', header: 'Motorista', wideOnly: true },
    { key: 'routeName', header: 'Rota de entrega' },
    { key: 'totalStops', header: 'Paradas', wideOnly: true, align: 'right' },
    { key: 'totalBoxes', header: 'Caixas', wideOnly: true, align: 'right', render: (m) => `${fmtNumber(m.totalBoxes ?? 0)} Cx` },
    { key: 'totalAmount', header: 'Total carga', align: 'right', render: (m) => fmtMoney(m.totalAmount ?? 0) },
    { key: 'totalAmountToCollect', header: 'A cobrar', align: 'right', render: (m) => fmtMoney(m.totalAmountToCollect ?? 0) },
    { key: 'status', header: 'Estado', render: (m) => <Badge tone={MANIFEST_STATUS[m.status ?? '']?.tone ?? 'slate'}>{MANIFEST_STATUS[m.status ?? '']?.label ?? m.status ?? '—'}</Badge> },
    {
      key: 'actions', header: '', align: 'right', sortable: false,
      render: (m) => (
        <div className="flex justify-end gap-1" onClick={(e) => e.stopPropagation()}>
          <Button size="xs" variant="outline" icon={<HiOutlinePrinter />} onClick={() => print(m.id!)}>Imprimir A4</Button>
          {m.status === 'IN_TRANSIT' && <Button size="xs" variant="success" icon={<HiOutlineCheckCircle />} onClick={() => setCompleting(m)}>Concluir rota</Button>}
        </div>
      ),
    },
  ];

  return (
    <>
      <p className="mb-3 text-sm text-muted">Manifestos emitidos, com a viatura, a rota e o estado de cada entrega.</p>
      <DataTable columns={cols} rows={rows} loading={list.isLoading} onRowClick={setViewing}
        searchPlaceholder="Pesquisar por número, viatura, motorista ou rota…"
        toolbar={<>
          <Select value={statusFilter} onChange={(e) => setStatusFilter(e.target.value)} placeholder="Todos os estados"
            options={Object.entries(MANIFEST_STATUS).map(([value, m]) => ({ value, label: m.label }))} />
          <Button variant="success" icon={<HiOutlinePlus />} onClick={() => setCreateOpen(true)}>Novo manifesto</Button>
        </>} />

      <CreateManifestModal open={createOpen} onClose={() => setCreateOpen(false)} vehicles={vehicles} />
      <ManifestDetailModal manifest={viewing} onClose={() => setViewing(null)} />
      <ConfirmDialog open={!!completing} onClose={() => setCompleting(null)} loading={complete.isPending} tone="success"
        title="Concluir rota" confirmLabel="Concluir" message={`Marcar o manifesto ${completing?.manifestNumber ?? ''} como concluído?`}
        onConfirm={() => completing && complete.mutate(completing)} />
    </>
  );
}

function ManifestDetailModal({ manifest, onClose }: { manifest: FleetManifestDTO | null; onClose: () => void }) {
  const id = manifest?.id;
  const q = useApi(['fleet', 'manifests', id], () => fleetApi.getManifest(id!), { enabled: id != null });
  const m = q.data;
  return (
    <Modal open={!!manifest} onClose={onClose} title={`Manifesto ${manifest?.manifestNumber ?? ''}`} size="lg"
      footer={<><Button variant="outline" onClick={onClose}>Fechar</Button>{id != null && <Button icon={<HiOutlinePrinter />} onClick={() => print(id)}>Imprimir A4</Button>}</>}>
      {q.isLoading || !m ? <Loading /> : (
        <div className="space-y-4">
          <FormGrid>
            <Info k="Viatura" v={`${m.vehiclePlate ?? '—'} ${m.vehicleModel ?? ''}`} />
            <Info k="Motorista" v={`${m.driverName ?? '—'}${m.driverPhone ? ` · ${m.driverPhone}` : ''}`} />
            <Info k="Rota" v={m.routeName ?? '—'} />
            <Info k="Hora prevista" v={m.departureTime ?? '—'} />
            <Info k="Total carga" v={fmtMoney(m.totalAmount ?? 0)} />
            <Info k="A cobrar" v={fmtMoney(m.totalAmountToCollect ?? 0)} />
          </FormGrid>
          {m.notes && <p className="text-sm text-slate-600 dark:text-slate-300">{m.notes}</p>}
          <DataTable search={false} rows={m.stops} rowKey={(_, i) => i} columns={[
            { key: 'sequence', header: '#' },
            { key: 'documentNumber', header: 'Documento' },
            { key: 'clientName', header: 'Cliente' },
            { key: 'deliveryAddress', header: 'Morada' },
            { key: 'contactPhone', header: 'Contacto' },
            { key: 'boxCount', header: 'Caixas', align: 'right' },
            { key: 'totalAmount', header: 'Valor', align: 'right', render: (x) => fmtMoney(x.totalAmount ?? 0) },
            { key: 'amountToCollect', header: 'A cobrar', align: 'right', render: (x) => fmtMoney(x.amountToCollect ?? 0) },
            { key: 'paymentTerms', header: 'Pagamento' },
          ]} />
        </div>
      )}
    </Modal>
  );
}
function Info({ k, v }: { k: string; v: string }) {
  return <div><div className="text-xs text-muted">{k}</div><div className="text-sm font-medium">{v}</div></div>;
}

function CreateManifestModal({ open, onClose, vehicles }: { open: boolean; onClose: () => void; vehicles: VehicleDTO[] }) {
  const guides = useApi(['fleet', 'delivery-guides'], fleetApi.listDeliveryGuides, { enabled: open });
  const [vehicleId, setVehicleId] = useState('');
  const [driver, setDriver] = useState('');
  const [phone, setPhone] = useState('');
  const [route, setRoute] = useState('');
  const [time, setTime] = useState('08:00');
  const [notes, setNotes] = useState('');
  const [selected, setSelected] = useState<Set<number>>(new Set());
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    if (!open) return;
    setVehicleId(''); setDriver(''); setPhone(''); setRoute(''); setTime('08:00'); setNotes(''); setSelected(new Set()); setError(null);
  }, [open]);

  const save = useAction((req: CreateFleetManifestRequest) => fleetApi.createManifest(req), {
    success: (m) => `Manifesto ${m?.manifestNumber ?? ''} emitido para a rota ${route.trim()}.`,
    invalidate: [['fleet', 'manifests']],
    onSuccess: (m) => { onClose(); if (m?.id) print(m.id); },
  });

  const chosen = (guides.data ?? []).filter((g) => g.id != null && selected.has(g.id));
  const total = chosen.reduce((s, g) => s + (g.totalAmount ?? 0), 0);
  const toggle = (id: number, on: boolean) => setSelected((s) => { const n = new Set(s); if (on) n.add(id); else n.delete(id); return n; });

  const submit = () => {
    setError(null);
    if (chosen.length === 0) return setError('Seleccione pelo menos uma Guia de Remessa para o manifesto.');
    if (!driver.trim()) return setError('Indique o condutor / motorista da rota.');
    if (!route.trim()) return setError('Indique a rota de distribuição.');
    save.mutate({
      vehicleId: vehicleId ? Number(vehicleId) : null, driverName: driver.trim(), driverPhone: phone.trim(), routeName: route.trim(),
      departureTime: time.trim(), notes: notes.trim(), deliveryGuideIds: chosen.map((g) => g.id!),
    });
  };

  const guideCols: Column<DeliveryGuideDTO>[] = [
    { key: 'sel', header: '', sortable: false, render: (g) => <Checkbox label="" checked={selected.has(g.id!)} onChange={(v) => toggle(g.id!, v)} /> },
    { key: 'guideNumber', header: 'Nº guia' },
    { key: 'guideDate', header: 'Data', render: (g) => fmtDate(g.guideDate) },
    { key: 'clientName', header: 'Destinatário / cliente' },
    { key: 'status', header: 'Estado' },
    { key: 'totalAmount', header: 'Valor total', align: 'right', render: (g) => fmtMoney(g.totalAmount ?? 0) },
  ];

  return (
    <Modal open={open} onClose={onClose} title="Gerar manifesto de carga e rota" size="xl"
      footer={<><Button variant="outline" onClick={onClose}>Cancelar</Button><Button loading={save.isPending} onClick={submit}>Emitir manifesto</Button></>}>
      <div className="space-y-4">
        <p className="text-sm text-muted">Escolha a viatura, o motorista e as guias que seguem nesta rota.</p>
        <FormGrid>
          <Select label="Viatura" value={vehicleId} placeholder="— Seleccione a viatura —" containerClassName="field-full"
            onChange={(e) => {
              setVehicleId(e.target.value);
              const v = vehicles.find((x) => String(x.id) === e.target.value);
              if (v?.assignedDriverName?.trim()) setDriver(v.assignedDriverName);
            }}
            options={vehicles.map((v) => ({ value: v.id!, label: `${v.licensePlate ?? ''} — ${v.make ?? ''} ${v.model ?? ''}${v.assignedDriverName ? ` (${v.assignedDriverName})` : ''}` }))} />
          <Input label="Motorista / condutor" required value={driver} onChange={(e) => setDriver(e.target.value)} />
          <Input label="Contacto / tel." value={phone} onChange={(e) => setPhone(e.target.value)} />
          <Input label="Rota de distribuição" required value={route} onChange={(e) => setRoute(e.target.value)} />
          <Input label="Hora prevista" value={time} onChange={(e) => setTime(e.target.value)} />
          <Input label="Observações" value={notes} onChange={(e) => setNotes(e.target.value)} containerClassName="field-full" />
        </FormGrid>
        <div className="text-sm font-semibold">Guias de remessa incluídas ({chosen.length}) — Total: {fmtMoney(total)}</div>
        <DataTable columns={guideCols} rows={guides.data} loading={guides.isLoading} pageSize={10} onRowClick={(g) => toggle(g.id!, !selected.has(g.id!))}
          empty={<p className="py-6 text-center text-sm text-muted">Não existem guias de remessa disponíveis para expedição.</p>} />
        {error && <p className="text-sm text-red-600">{error}</p>}
      </div>
    </Modal>
  );
}
