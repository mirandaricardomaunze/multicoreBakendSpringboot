/**
 * Agenda de Encomendas — equivalente a gui/sector/CustomOrdersPanel.java (SectorModules.addCustomOrders).
 * Encomendas com data de entrega, estado na cozinha e sinal pago; à direita a personalização e a fotografia.
 * As encomendas são criadas em Pedidos; aqui recebem data, hora, personalização e fotografia.
 */
import { useEffect, useMemo, useState } from 'react';
import toast from 'react-hot-toast';
import {
  HiArrowPath, HiOutlineBanknotes, HiOutlineCalendar, HiOutlineCalendarDays, HiOutlineCheckCircle, HiOutlineClock,
  HiOutlinePencil, HiOutlinePhoto, HiOutlinePrinter, HiOutlineQueueList, HiOutlineFire,
} from 'react-icons/hi2';
import {
  Badge, Button, Card, DataTable, EmptyState, ErrorState, Input, KpiCard, KpiGrid, Modal, PageHeader, Select, Textarea, type Column, type Tone, ActionMenu, toastWarning, useRevealDetail,
} from '@/components/ui';
import { useAction, useApi } from '@/hooks/api';
import { useCanChangeRecords } from '@/hooks/useAccess';
import { errorText, openBlob } from '@/api/http';
import { sectorCustomOrdersApi } from '@/api/modules/sectorCustomOrders';
import { companyId, sectorLookups } from '@/api/modules/sectorLookups';
import type { CustomOrderDTO, CustomOrderStage, DeliveryMode, SaveCustomOrderRequest } from '@/contracts/generated';
import { fmtDate, fmtInt, fmtMoney, fmtNumber, today } from '@/lib/format';
import { sum } from '@/components/sector/shared';
import { SearchPicker } from '@/components/sector/SearchPicker';

const KEY = ['sector', 'custom-orders'];
const PERIODS = [{ value: 0, label: 'Hoje' }, { value: 1, label: 'Amanhã' }, { value: 7, label: 'Próximos 7 dias' },
  { value: 14, label: 'Próximos 14 dias' }, { value: 30, label: 'Próximos 30 dias' }];
const STAGES: Array<{ value: CustomOrderStage; label: string; tone: Tone }> = [
  { value: 'TO_PRODUCE', label: 'POR PRODUZIR', tone: 'amber' }, { value: 'IN_PRODUCTION', label: 'EM PRODUÇÃO', tone: 'blue' },
  { value: 'READY', label: 'PRONTA', tone: 'green' }, { value: 'DELIVERED', label: 'ENTREGUE', tone: 'slate' },
];
const stageOf = (s: CustomOrderStage | null | undefined) => STAGES.find((x) => x.value === (s ?? 'TO_PRODUCE')) ?? STAGES[0];

function plusDays(n: number): string {
  const d = new Date(`${today()}T00:00:00`);
  d.setDate(d.getDate() + n);
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`;
}
const hhmm = (t: string | null | undefined) => (t ? t.slice(0, 5) : '');
function itemsText(o: CustomOrderDTO): string {
  const lines = o.lines ?? [];
  if (!lines.length) return '—';
  const first = `${fmtNumber(lines[0].quantity)} × ${lines[0].productName ?? ''}`;
  return lines.length === 1 ? first : `${first} +${lines.length - 1}`;
}

export default function AgendaEncomendasPage() {
  // A seller reads the agenda and prints the kitchen sheet; scheduling and changing orders stay with management (SellerWritePolicy).
  const canChange = useCanChangeRecords();
  const [days, setDays] = useState(7);
  const [stage, setStage] = useState('');
  const from = days === 1 ? plusDays(1) : today();
  const to = days <= 1 ? from : plusDays(days);
  const agenda = useApi([...KEY, from, to], () => sectorCustomOrdersApi.agenda(from, to));
  const [selectedId, setSelectedId] = useState<number | null>(null);
  const detailGrid = useRevealDetail(selectedId);
  const [editor, setEditor] = useState<{ orderId: number; orderNumber: string; existing: CustomOrderDTO | null } | null>(null);
  const [scheduling, setScheduling] = useState(false);
  const [stageDialog, setStageDialog] = useState<CustomOrderDTO | null>(null);
  const [printing, setPrinting] = useState(false);

  const all = agenda.data ?? [];
  const selected = all.find((o) => o.orderId === selectedId) ?? null;
  const rows = all.filter((o) => !stage || (o.stage ?? 'TO_PRODUCE') === stage);
  const busy = agenda.isLoading;
  const todayStr = today();

  const sendToPlan = useAction((o: CustomOrderDTO) => sectorCustomOrdersApi.sendToPlan(o.orderId!), {
    invalidate: [KEY],
    onSuccess: (r) => {
      toast.success(`No plano de ${fmtDate(selected?.deliveryDate)}: ${(r?.planned ?? []).join(', ')}.`);
      if ((r?.withoutRecipe ?? []).length) toastWarning(`Artigos sem receita — não entraram no plano (sem receita activa): ${(r?.withoutRecipe ?? []).join(', ')}.`);
    },
  });

  const printSheet = async (o: CustomOrderDTO) => {
    setPrinting(true);
    try { await openBlob(sectorCustomOrdersApi.sheet(o.orderId!)); } catch (e) { toast.error(`Não foi possível gerar a ficha: ${errorText(e)}`); } finally { setPrinting(false); }
  };

  const columns: Column<CustomOrderDTO>[] = [
    { key: 'deliveryDate', header: 'Entrega', render: (o) => fmtDate(o.deliveryDate) },
    { key: 'deliveryTime', header: 'Hora', render: (o) => hhmm(o.deliveryTime) || '—' },
    { key: 'orderNumber', header: 'Encomenda' },
    { key: 'clientName', header: 'Cliente' },
    { key: 'items', header: 'Artigos', value: itemsText, render: itemsText },
    { key: 'mode', header: 'Modo', value: (o) => (o.mode === 'DELIVERY' ? 'Entrega' : 'Levanta'), render: (o) => (o.mode === 'DELIVERY' ? 'Entrega' : 'Levanta') },
    { key: 'stage', header: 'Estado', value: (o) => stageOf(o.stage).label, render: (o) => <Badge tone={stageOf(o.stage).tone}>{stageOf(o.stage).label}</Badge> },
    { key: 'advancePaid', header: 'Sinal', align: 'right', render: (o) => fmtMoney(o.advancePaid) },
    { key: 'total', header: 'Total', align: 'right', render: (o) => fmtMoney(o.total) },
    { key: 'sentToPlan', header: 'Produção', value: (o) => (o.sentToPlan ? 'No plano' : '—'), render: (o) => (o.sentToPlan ? <Badge tone="blue">No plano</Badge> : '—') },
  ];

  return (
    <>
      <PageHeader title="Agenda de Encomendas" icon={<HiOutlineCalendar />}
        subtitle="Bolos, salgados e carne por encomenda: dia e hora de entrega, personalização com fotografia e produção do dia." />
      <KpiGrid>
        <KpiCard label="Encomendas" hint="No período escolhido" tone="blue" icon={<HiOutlineCalendarDays />} value={busy ? '…' : fmtInt(all.length)} />
        <KpiCard label="Para hoje" hint="Entregas de hoje" tone="amber" icon={<HiOutlineClock />} value={busy ? '…' : fmtInt(all.filter((o) => o.deliveryDate === todayStr).length)} />
        <KpiCard label="Prontas" hint="À espera do cliente" tone="green" icon={<HiOutlineCheckCircle />} value={busy ? '…' : fmtInt(all.filter((o) => o.stage === 'READY').length)} />
        <KpiCard label="Por receber" hint="Total menos sinais" tone="slate" icon={<HiOutlineBanknotes />}
          value={busy ? '…' : fmtMoney(sum(all, (o) => Math.max(0, (o.total ?? 0) - (o.advancePaid ?? 0))))} />
      </KpiGrid>

      <div ref={detailGrid} className="grid gap-4 2xl:grid-cols-[minmax(0,2fr)_minmax(0,1fr)]">
        <div>
          {agenda.error ? <ErrorState error={agenda.error} onRetry={() => agenda.refetch()} /> : (
            <DataTable columns={columns} rows={rows} loading={busy} rowKey={(o) => o.orderId ?? 0} selectedKey={selectedId}
              onRowClick={(o) => setSelectedId(o.orderId ?? null)} searchPlaceholder="Cliente, encomenda ou artigo…"
              toolbar={<>
                <Select value={days} onChange={(e) => setDays(Number(e.target.value))} className="w-40" options={PERIODS} />
                <Select value={stage} onChange={(e) => setStage(e.target.value)} className="w-40"
                  options={[{ value: '', label: 'Todos os estados' }, ...STAGES.map((s) => ({ value: s.value, label: s.label }))]} />
                <Button variant="outline" icon={<HiArrowPath />} onClick={() => agenda.refetch()} aria-label="Actualizar" />
              </>} />
          )}
          <div className="mt-3 flex flex-wrap gap-2">
            {canChange ? <>
              <Button variant="success" icon={<HiOutlineCalendarDays />} title="Dá data, hora e personalização a uma encomenda criada em Pedidos"
                onClick={() => setScheduling(true)}>Agendar Encomenda</Button>
              <ActionMenu label="Acções">
                <Button icon={<HiOutlinePencil />} disabled={!selected}
                  onClick={() => selected && setEditor({ orderId: selected.orderId!, orderNumber: selected.orderNumber ?? '', existing: selected })}>Entrega e Personalização</Button>
                <Button variant="outline" icon={<HiOutlineFire />} title="Soma os artigos ao plano de produção do dia da entrega"
                  disabled={!selected || selected.sentToPlan || selected.stage === 'DELIVERED'} loading={sendToPlan.isPending}
                  onClick={() => selected && sendToPlan.mutate(selected)}>Enviar para Produção</Button>
                <Button variant="outline" icon={<HiOutlineQueueList />} disabled={!selected} onClick={() => selected && setStageDialog(selected)}>Mudar Estado</Button>
                <Button variant="outline" icon={<HiOutlinePrinter />} disabled={!selected} loading={printing} onClick={() => selected && printSheet(selected)}>Ficha da Cozinha</Button>
              </ActionMenu>
            </> : (
              <Button variant="outline" icon={<HiOutlinePrinter />} disabled={!selected} loading={printing} onClick={() => selected && printSheet(selected)}>Ficha da Cozinha</Button>
            )}
          </div>
        </div>
        <div>
          {selected ? <OrderDetail order={selected} /> : (
            <Card><EmptyState title="Personalização" description="Escolha uma encomenda para ver o que escrever, a fotografia de referência e o contacto do cliente." /></Card>
          )}
        </div>
      </div>

      {scheduling && <ScheduleModal onClose={() => setScheduling(false)}
        onChosen={(id, number) => { setScheduling(false); setEditor({ orderId: id, orderNumber: number, existing: null }); }} />}
      {editor && <EditorModal {...editor} onClose={() => setEditor(null)} onSaved={(o) => { setEditor(null); setSelectedId(o.orderId ?? null); }} />}
      {stageDialog && <StageModal order={stageDialog} onClose={() => setStageDialog(null)} />}
    </>
  );
}

function OrderDetail({ order: o }: { order: CustomOrderDTO }) {
  const [photo, setPhoto] = useState<{ url?: string; text: string }>({ text: '' });
  useEffect(() => {
    if (!o.hasImage) { setPhoto({ text: 'Sem fotografia de referência' }); return; }
    let url: string | undefined;
    let alive = true;
    setPhoto({ text: 'A carregar a fotografia…' });
    sectorCustomOrdersApi.image(o.orderId!).then((blob) => {
      if (!alive) return;
      url = URL.createObjectURL(blob);
      setPhoto({ url, text: '' });
    }).catch(() => alive && setPhoto({ text: 'Fotografia indisponível' }));
    return () => { alive = false; if (url) URL.revokeObjectURL(url); };
  }, [o.orderId, o.hasImage]);
  const due = Math.max(0, (o.total ?? 0) - (o.advancePaid ?? 0));
  return (
    <Card title={`${o.orderNumber ?? ''}  ·  ${o.clientName ?? ''}`}>
      <div className="space-y-2 text-sm">
        <div><b>Entrega:</b> {fmtDate(o.deliveryDate)}{o.deliveryTime ? ` às ${hhmm(o.deliveryTime)}` : ''}</div>
        <div><b>Modo:</b> {o.mode === 'DELIVERY' ? `entrega em ${o.deliveryAddress || '—'}` : 'levanta na loja'}</div>
        <div><b>Contacto:</b> {o.contactPhone || '—'}</div>
        <div><b>Sinal pago:</b> {fmtMoney(o.advancePaid)} · <b>falta pagar:</b> {fmtMoney(due)}</div>
        <div>
          <b>Artigos:</b>
          <ul className="ml-4 list-disc">{(o.lines ?? []).map((l, i) => <li key={i}>{fmtNumber(l.quantity)} × {l.productName}</li>)}</ul>
        </div>
        <div>
          <b>Personalização:</b>
          <p className="whitespace-pre-wrap">{o.personalization || <i>Sem personalização</i>}</p>
        </div>
        <div className="flex min-h-[120px] items-center justify-center rounded-lg bg-thead p-2 text-xs text-muted">
          {photo.url ? <img src={photo.url} alt="Fotografia de referência" className="max-h-56 max-w-full rounded" /> : <span className="flex items-center gap-1"><HiOutlinePhoto /> {photo.text}</span>}
        </div>
      </div>
    </Card>
  );
}

function ScheduleModal({ onClose, onChosen }: { onClose: () => void; onChosen: (id: number, number: string) => void }) {
  const pending = useApi(['sector', 'lookups', 'pending-orders'], sectorLookups.getPendingOrdersByCompany);
  const [orderId, setOrderId] = useState<number | null>(null);
  const [error, setError] = useState<string>();
  const items = useMemo(() => (pending.data ?? []).filter((o) => o.id != null).map((o) => ({
    id: o.id!, label: `${o.orderNumber ?? ''}  ·  ${o.clientName ?? ''}`, search: `${o.orderNumber ?? ''} ${o.clientName ?? ''}`,
  })), [pending.data]);
  const empty = !pending.isLoading && !pending.error && items.length === 0;
  return (
    <Modal open onClose={onClose} title="Agendar Encomenda" size="sm"
      footer={<><Button variant="outline" onClick={onClose}>Cancelar</Button>
        <Button disabled={empty} onClick={() => {
          const o = (pending.data ?? []).find((x) => x.id === orderId);
          if (!o) return setError('Escolha a encomenda.');
          onChosen(o.id!, o.orderNumber ?? '');
        }}>Continuar</Button></>}>
      <div className="space-y-3">
        <p className="text-xs text-muted">Escolha a encomenda criada em Pedidos</p>
        {pending.error ? <ErrorState error={pending.error} onRetry={() => pending.refetch()} />
          : empty ? <p className="text-sm">Sem encomendas abertas. Crie primeiro a encomenda em Pedidos e volte aqui para a agendar.</p>
            : <SearchPicker label="Encomenda" items={items} value={orderId} onChange={setOrderId} error={error}
              placeholder={pending.isLoading ? 'A carregar…' : 'Pesquisar encomenda por número ou cliente'} />}
      </div>
    </Modal>
  );
}

function EditorModal({ orderId, orderNumber, existing, onClose, onSaved }: {
  orderId: number; orderNumber: string; existing: CustomOrderDTO | null; onClose: () => void; onSaved: (o: CustomOrderDTO) => void;
}) {
  const [date, setDate] = useState(existing?.deliveryDate ?? plusDays(1));
  const [time, setTime] = useState(hhmm(existing?.deliveryTime));
  const [mode, setMode] = useState<DeliveryMode>(existing?.mode === 'DELIVERY' ? 'DELIVERY' : 'PICKUP');
  const [address, setAddress] = useState(existing?.deliveryAddress ?? '');
  const [phone, setPhone] = useState(existing?.contactPhone ?? '');
  const [personalization, setPersonalization] = useState(existing?.personalization ?? '');
  const [image, setImage] = useState<string | null>(null);
  const [remove, setRemove] = useState(false);
  const [photoState, setPhotoState] = useState(existing?.hasImage ? 'Tem fotografia (escolha outra para substituir)' : 'Sem fotografia');
  const [errors, setErrors] = useState<Record<string, string>>({});

  const save = useAction((req: SaveCustomOrderRequest) => sectorCustomOrdersApi.save(orderId, req), {
    success: (o) => `Encomenda ${orderNumber} agendada para ${fmtDate(o?.deliveryDate)}.`, invalidate: [KEY], onSuccess: onSaved,
  });

  const pickFile = (file: File | undefined) => {
    if (!file) return;
    if (file.size > 2_000_000) { setPhotoState('A fotografia tem mais de 2 MB: escolha uma mais pequena.'); return; }
    const reader = new FileReader();
    reader.onload = () => {
      const s = String(reader.result ?? '');
      setImage(s.includes(',') ? s.slice(s.indexOf(',') + 1) : s);
      setRemove(false);
      setPhotoState(file.name);
    };
    reader.onerror = () => setPhotoState('Não foi possível ler a fotografia.');
    reader.readAsDataURL(file);
  };

  const submit = () => {
    const e: Record<string, string> = {};
    let hour: string | null = null;
    if (time.trim()) {
      const t = time.trim().length === 4 ? `0${time.trim()}` : time.trim();
      if (!/^([01]\d|2[0-3]):[0-5]\d$/.test(t)) e.time = 'Use o formato HH:MM, por exemplo 15:30.';
      else hour = `${t}:00`;
    }
    if (!date) e.date = 'Indique o dia de entrega.';
    setErrors(e);
    if (Object.keys(e).length) return;
    save.mutate({
      companyId: companyId(), deliveryDate: date, deliveryTime: hour, mode, deliveryAddress: address.trim(),
      contactPhone: phone.trim(), personalization: personalization.trim(), imageBase64: image, removeImage: remove,
    });
  };

  return (
    <Modal open onClose={onClose} title={`Encomenda ${orderNumber}`} size="md"
      footer={<><Button variant="outline" onClick={onClose}>Cancelar</Button><Button loading={save.isPending} onClick={submit}>Guardar</Button></>}>
      <div className="form-flow">
        <p className="text-xs text-muted">Entrega e personalização</p>
        <div className="form-flow">
          <Input label="Dia de entrega" type="date" required error={errors.date} value={date} onChange={(e) => setDate(e.target.value)} />
          <Input label="Hora (HH:MM)" hint="Vazio = sem hora marcada" error={errors.time} value={time} onChange={(e) => setTime(e.target.value)} />
        </div>
        <Select label="Modo" value={mode} onChange={(e) => setMode(e.target.value as DeliveryMode)}
          options={[{ value: 'PICKUP', label: 'Levanta na loja' }, { value: 'DELIVERY', label: 'Entrega na morada' }]} />
        <Input label="Morada de entrega" value={address} onChange={(e) => setAddress(e.target.value)} />
        <Input label="Contacto do cliente" value={phone} onChange={(e) => setPhone(e.target.value)} />
        <Textarea label="Personalização (texto no bolo, corte, embalagem)" rows={4} value={personalization} onChange={(e) => setPersonalization(e.target.value)} />
        <div className="space-y-1">
          <span className="block text-xs font-medium text-slate-600 dark:text-slate-300">Fotografia de referência</span>
          <div className="flex flex-wrap items-center gap-2">
            <Input type="file" accept="image/jpeg,image/png" className="max-w-xs" onChange={(e) => pickFile(e.target.files?.[0])} />
            <Button variant="outline" size="sm" onClick={() => { setImage(null); setRemove(true); setPhotoState('A fotografia será retirada'); }}>Retirar</Button>
            <span className="text-xs text-muted">{photoState}</span>
          </div>
        </div>
      </div>
    </Modal>
  );
}

function StageModal({ order, onClose }: { order: CustomOrderDTO; onClose: () => void }) {
  const [stage, setStage] = useState<CustomOrderStage>(order.stage ?? 'TO_PRODUCE');
  const change = useAction(() => sectorCustomOrdersApi.stage(order.orderId!, stage), {
    success: (r) => `Encomenda ${order.orderNumber ?? ''}: ${stageOf(r?.stage).label.toLowerCase()}.`, invalidate: [KEY], onSuccess: onClose,
  });
  return (
    <Modal open onClose={onClose} title={`Estado da Encomenda ${order.orderNumber ?? ''}`} size="sm"
      footer={<><Button variant="outline" onClick={onClose}>Cancelar</Button><Button loading={change.isPending} onClick={() => change.mutate()}>Guardar</Button></>}>
      <div className="space-y-3">
        <p className="text-xs text-muted">Onde está a encomenda na cozinha</p>
        <Select label="Estado" value={stage} onChange={(e) => setStage(e.target.value as CustomOrderStage)}
          options={STAGES.map((s) => ({ value: s.value, label: s.label }))} />
      </div>
    </Modal>
  );
}

