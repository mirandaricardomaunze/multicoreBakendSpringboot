/**
 * Báscula — equivalente a gui/sector/WeighbridgePanel.java (SectorModules.addWeighbridge).
 * «1.ª Pesagem» regista o camião à entrada; «2.ª Pesagem» à saída dá o peso líquido e imprime o talão.
 * A web não lê balanças série: o peso é sempre escrito e fica marcado como manual (fromScale = false), tal como o
 * desktop num posto sem balança ligada.
 */
import { useMemo, useState } from 'react';
import toast from 'react-hot-toast';
import {
  HiArrowPath, HiOutlineArrowLeftOnRectangle, HiOutlineArrowRightOnRectangle, HiOutlineCheckBadge, HiOutlineHandRaised,
  HiOutlinePrinter, HiOutlineScale, HiOutlineTruck,
} from 'react-icons/hi2';
import { Badge, Button, Card, DataTable, ErrorState, Input, KpiCard, KpiGrid, Modal, PageHeader, Select, type Column, ActionMenu } from '@/components/ui';
import { useAction, useApi } from '@/hooks/api';
import { useCanChangeRecords } from '@/hooks/useAccess';
import { errorText, openBlob } from '@/api/http';
import { sectorWeighbridgeApi } from '@/api/modules/sectorWeighbridge';
import { companyId, requestKey } from '@/api/modules/sectorLookups';
import type { FirstWeighingRequest, SecondWeighingRequest, WeighingTicketDTO } from '@/contracts/generated';
import { fmtInt, today } from '@/lib/format';
import { datePart, parseNum, sum, useProducts } from '@/components/sector/shared';
import { SearchPicker, productItems } from '@/components/sector/SearchPicker';

const KEY = ['sector', 'weighbridge'];
const kg = (v: number | null | undefined) => (v == null ? '—' : new Intl.NumberFormat('pt-MZ', { maximumFractionDigits: 0 }).format(v));
const time = (v: string | null | undefined) => {
  if (!v) return '';
  const d = new Date(v);
  return Number.isNaN(d.getTime()) ? v : d.toLocaleString('pt-PT', { day: '2-digit', month: '2-digit', hour: '2-digit', minute: '2-digit' });
};
const stateLabel = (t: WeighingTicketDTO) => (t.status === 'OPEN' ? 'NO RECINTO' : 'CONCLUÍDO');

async function printTicket(t: WeighingTicketDTO) {
  try { await openBlob(sectorWeighbridgeApi.pdf(t.id!)); } catch (e) { toast.error(`Não foi possível gerar o talão: ${errorText(e)}`); }
}

export default function BasculaPage() {
  // A seller reads and prints tickets; weighing trucks in and out stays with management (SellerWritePolicy).
  const canChange = useCanChangeRecords();
  const tickets = useApi([...KEY, 'tickets'], () => sectorWeighbridgeApi.tickets(7));
  const [state, setState] = useState('');
  const [selectedId, setSelectedId] = useState<number | null>(null);
  const [firstOpen, setFirstOpen] = useState(false);
  const [second, setSecond] = useState<WeighingTicketDTO | null>(null);

  const all = tickets.data ?? [];
  const selected = all.find((t) => t.id === selectedId) ?? null;
  const rows = all.filter((t) => !state || t.status === state);
  const closedToday = all.filter((t) => t.secondAt && datePart(t.secondAt) === today());
  const tonnes = (sum(closedToday, (t) => t.netWeight) / 1000).toFixed(2).replace('.', ',');
  const busy = tickets.isLoading;

  const columns: Column<WeighingTicketDTO>[] = [
    { key: 'number', header: 'Talão' },
    { key: 'status', header: 'Estado', value: stateLabel, render: (t) => <Badge tone={t.status === 'OPEN' ? 'amber' : 'green'}>{stateLabel(t)}</Badge> },
    { key: 'plate', header: 'Matrícula' },
    { key: 'direction', header: 'Sentido', wideOnly: true, value: (t) => (t.direction === 'IN' ? 'Entrada' : 'Saída'), render: (t) => (t.direction === 'IN' ? 'Entrada' : 'Saída') },
    { key: 'counterparty', header: 'Cliente / fornecedor', render: (t) => t.counterparty || '—' },
    { key: 'productName', header: 'Artigo', render: (t) => t.productName || '—' },
    { key: 'firstWeight', header: '1.ª pesagem', wideOnly: true, align: 'right', render: (t) => `${kg(t.firstWeight)}  ·  ${time(t.firstAt)}` },
    { key: 'secondWeight', header: '2.ª pesagem', wideOnly: true, align: 'right', render: (t) => (t.secondWeight == null ? '—' : `${kg(t.secondWeight)}  ·  ${time(t.secondAt)}`) },
    { key: 'netWeight', header: 'Líquido (kg)', align: 'right', render: (t) => kg(t.netWeight) },
    { key: 'manual', header: 'Leitura', value: (t) => (t.manual ? 'Manual' : 'Balança'), render: (t) => (t.manual ? <Badge tone="red">Manual</Badge> : 'Balança') },
  ];

  return (
    <>
      <PageHeader title="Báscula" icon={<HiOutlineScale />}
        subtitle="Pesagem de camiões à entrada e à saída: peso líquido, talão de pesagem e pesos escritos à mão assinalados." />
      <KpiGrid>
        <KpiCard label="No recinto" hint="Camiões por pesar à saída" tone="amber" icon={<HiOutlineTruck />} value={busy ? '…' : fmtInt(all.filter((t) => t.status === 'OPEN').length)} />
        <KpiCard label="Pesagens hoje" hint="Talões concluídos" tone="green" icon={<HiOutlineCheckBadge />} value={busy ? '…' : fmtInt(closedToday.length)} />
        <KpiCard label="Toneladas hoje" hint="Peso líquido" tone="blue" icon={<HiOutlineScale />} value={busy ? '…' : `${tonnes} t`} />
        <KpiCard label="Pesos manuais" hint="Escritos à mão (7 dias)" tone="red" icon={<HiOutlineHandRaised />} value={busy ? '…' : fmtInt(all.filter((t) => t.manual).length)} />
      </KpiGrid>

      <Card className="mb-4">
        <div className="flex flex-wrap items-center gap-4">
          <HiOutlineTruck className="h-7 w-7 text-blue-500" />
          <div>
            <div className="text-xs text-muted">Peso na báscula</div>
            <div className="text-2xl font-bold">— kg</div>
          </div>
          <div className="text-sm text-muted">Sem balança ligada neste posto: o peso terá de ser escrito (fica marcado como manual).</div>
        </div>
      </Card>

      {tickets.error ? <ErrorState error={tickets.error} onRetry={() => tickets.refetch()} /> : (
        <DataTable columns={columns} rows={rows} loading={tickets.isLoading} searchPlaceholder="Matrícula, talão ou cliente…"
          onRowClick={(t) => setSelectedId(t.id ?? null)} selectedKey={selectedId}
          toolbar={<>
            <Select value={state} onChange={(e) => setState(e.target.value)} className="w-36"
              options={[{ value: '', label: 'Todos' }, { value: 'OPEN', label: 'NO RECINTO' }, { value: 'CLOSED', label: 'CONCLUÍDO' }]} />
            <Button variant="outline" icon={<HiArrowPath />} onClick={() => tickets.refetch()} aria-label="Actualizar" />
            {canChange ? <>
              <ActionMenu label="Acções">
                <Button variant="secondary" icon={<HiOutlinePrinter />} disabled={!selected} onClick={() => selected && printTicket(selected)}>Imprimir Talão</Button>
                <Button icon={<HiOutlineArrowRightOnRectangle />} disabled={!selected || selected.status !== 'OPEN'} title="Camião à saída: calcula o peso líquido"
                  onClick={() => selected && setSecond(selected)}>2.ª Pesagem</Button>
              </ActionMenu>
              <Button variant="success" icon={<HiOutlineArrowLeftOnRectangle />} title="Camião à entrada" onClick={() => setFirstOpen(true)}>1.ª Pesagem</Button>
            </> : (
              <Button variant="secondary" icon={<HiOutlinePrinter />} disabled={!selected} onClick={() => selected && printTicket(selected)}>Imprimir Talão</Button>
            )}
          </>} />
      )}
      <p className="mt-2 text-xs text-muted">Talões de pesagem dos últimos 7 dias.</p>

      {firstOpen && <FirstWeighingModal onClose={() => setFirstOpen(false)} onDone={(t) => { setFirstOpen(false); setSelectedId(t.id ?? null); }} />}
      {second && <SecondWeighingModal ticket={second} onClose={() => setSecond(null)} />}
    </>
  );
}

function FirstWeighingModal({ onClose, onDone }: { onClose: () => void; onDone: (t: WeighingTicketDTO) => void }) {
  const products = useProducts();
  const items = useMemo(() => productItems(products.data), [products.data]);
  const [key] = useState(() => `TP-${requestKey()}`);
  const [plate, setPlate] = useState('');
  const [driver, setDriver] = useState('');
  const [direction, setDirection] = useState<'OUT' | 'IN'>('OUT');
  const [counterparty, setCounterparty] = useState('');
  const [productId, setProductId] = useState<number | null>(null);
  const [reference, setReference] = useState('');
  const [weight, setWeight] = useState('');
  const [errors, setErrors] = useState<Record<string, string>>({});

  const save = useAction((req: FirstWeighingRequest) => sectorWeighbridgeApi.first(req), {
    success: (t) => `Talão ${t?.number ?? ''}: ${t?.plate ?? ''} no recinto.`, invalidate: [KEY], onSuccess: onDone,
  });
  const submit = () => {
    const e: Record<string, string> = {};
    const w = parseNum(weight);
    if (!plate.trim()) e.plate = 'Indique a matrícula.';
    if (w == null || w <= 0) e.weight = 'Indique o peso.';
    setErrors(e);
    if (Object.keys(e).length) return;
    save.mutate({
      companyId: companyId(), plate: plate.trim(), driver: driver.trim(), direction, counterparty: counterparty.trim(),
      productId, reference: reference.trim(), weightKg: w, fromScale: false, notes: null, requestKey: key,
    });
  };

  return (
    <Modal open onClose={onClose} title="1.ª Pesagem" size="md"
      footer={<><Button variant="outline" onClick={onClose}>Cancelar</Button><Button loading={save.isPending} onClick={submit}>Registar Entrada</Button></>}>
      <div className="form-flow">
        <p className="text-xs text-muted">Camião à entrada</p>
        <Input label="Matrícula" required hint="Ex.: AAA-123-MP" error={errors.plate} value={plate} onChange={(e) => setPlate(e.target.value)} />
        <Input label="Motorista" value={driver} onChange={(e) => setDriver(e.target.value)} />
        <Select label="Sentido" value={direction} onChange={(e) => setDirection(e.target.value as 'OUT' | 'IN')}
          options={[{ value: 'OUT', label: 'Saída de material (venda)' }, { value: 'IN', label: 'Entrada de material (compra)' }]} />
        <Input label="Cliente / fornecedor" value={counterparty} onChange={(e) => setCounterparty(e.target.value)} />
        <SearchPicker label="Artigo" items={items} value={productId} onChange={setProductId} placeholder="Artigo (opcional): areia, brita, cimento…" />
        <Input label="Documento (fatura, guia)" value={reference} onChange={(e) => setReference(e.target.value)} />
        <Input label="Peso à entrada (kg)" required inputMode="decimal" error={errors.weight} hint="Escrito à mão fica marcado como manual"
          value={weight} onChange={(e) => setWeight(e.target.value)} />
      </div>
    </Modal>
  );
}

function SecondWeighingModal({ ticket, onClose }: { ticket: WeighingTicketDTO; onClose: () => void }) {
  const [weight, setWeight] = useState('');
  const [reference, setReference] = useState(ticket.reference ?? '');
  const [error, setError] = useState<string>();
  const save = useAction((req: SecondWeighingRequest) => sectorWeighbridgeApi.second(ticket.id!, req), {
    success: (t) => `Talão ${t?.number ?? ''}: líquido ${kg(t?.netWeight)} kg.`, invalidate: [KEY],
    onSuccess: (t) => { onClose(); void printTicket(t); },
  });
  const submit = () => {
    const w = parseNum(weight);
    if (w == null || w <= 0) return setError('Indique o peso.');
    save.mutate({ companyId: companyId(), weightKg: w, fromScale: false, reference: reference.trim() });
  };
  return (
    <Modal open onClose={onClose} title={`2.ª Pesagem ${ticket.number ?? ''}`} size="sm"
      footer={<><Button variant="outline" onClick={onClose}>Cancelar</Button><Button loading={save.isPending} onClick={submit}>Fechar Talão</Button></>}>
      <div className="form-flow">
        <p className="text-sm">
          {ticket.plate} entrou com {kg(ticket.firstWeight)} kg ({ticket.direction === 'OUT'
            ? 'vem buscar material: deve sair mais pesado' : 'traz material: deve sair mais leve'}).
        </p>
        <Input label="Peso à saída (kg)" required inputMode="decimal" error={error} value={weight} onChange={(e) => setWeight(e.target.value)} autoFocus />
        <Input label="Documento (fatura, guia)" value={reference} onChange={(e) => setReference(e.target.value)} />
      </div>
    </Modal>
  );
}
