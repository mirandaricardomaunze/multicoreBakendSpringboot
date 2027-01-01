/**
 * Entregas — DeliveryAgendaPanel, DeliveryScheduleActions (agendar, registar entrega, não entregue),
 * ScheduleDeliveryForm, ConfirmDeliveryForm (assinatura + foto) e SiteReturnActions/SiteReturnForm do desktop.
 */
import { useEffect, useMemo, useRef, useState, type PointerEvent } from 'react';
import toast from 'react-hot-toast';
import { HiOutlineArrowPath, HiOutlineArrowTopRightOnSquare, HiOutlineCamera, HiOutlinePhoto } from 'react-icons/hi2';
import { FileButton, Button, DataTable, Input, Loading, Modal, Select, StatusBadge, Textarea, type Column, toastWarning, FilterBar } from '@/components/ui';
import { useAction, useApi } from '@/hooks/api';
import { comercialDeliveryGuidesApi } from '@/api/modules/comercialDeliveryGuides';
import { fmtDate, fmtNumber, today } from '@/lib/format';
import type { DeliveryAgendaEntryDTO, DeliveryGuideDTO, VehicleDTO } from '@/contracts/generated';
import { useProducts } from '@/components/domain/inventory';
import { PackagingCountCell } from '@/components/domain/packaging';
import { compositionOf } from '@/lib/packaging';
import { toNum } from './shared';
import { LinesTable } from './OrderDialogs';

const INV = [['comercial', 'guides'], ['comercial', 'agenda']];
export const PERIODS = [{ value: 'MORNING', label: 'Manhã' }, { value: 'AFTERNOON', label: 'Tarde' }];

export const vehicleLabel = (v: VehicleDTO) => {
  const model = `${v.make ?? ''} ${v.model ?? ''}`.trim();
  return model ? `${v.licensePlate ?? ''} — ${model}` : (v.licensePlate ?? '');
};
export function useVehicles(enabled = true) {
  return useApi(['comercial', 'fleet-vehicles'], comercialDeliveryGuidesApi.listVehicles, { enabled, staleTime: 60_000 });
}
const tomorrow = () => {
  const d = new Date(Date.now() + 86400000);
  return new Date(d.getTime() - d.getTimezoneOffset() * 60000).toISOString().slice(0, 10);
};

/* ───────── Agenda de Entregas ───────── */
interface AgendaRow extends DeliveryAgendaEntryDTO { period: string; truck: string }

export function DeliveryAgendaView({ onOpenGuide }: { onOpenGuide: (guideId: number) => void }) {
  const [day, setDay] = useState(tomorrow());
  const [truck, setTruck] = useState('');
  const vehicles = useVehicles();
  const agenda = useApi(['comercial', 'agenda', day, truck], () => comercialDeliveryGuidesApi.agenda(day, truck ? Number(truck) : null), { enabled: !!day });
  const [sel, setSel] = useState<AgendaRow | null>(null);
  const rows = useMemo<AgendaRow[]>(() => (agenda.data?.vehicles ?? []).flatMap((v) => [
    ...(v.morning ?? []).map((e) => ({ ...e, period: 'Manhã', truck: v.vehicleLabel ?? '—' })),
    ...(v.afternoon ?? []).map((e) => ({ ...e, period: 'Tarde', truck: v.vehicleLabel ?? '—' })),
  ]), [agenda.data]);
  const columns: Column<AgendaRow>[] = [
    { key: 'period', header: 'Período' }, { key: 'truck', header: 'Camião' }, { key: 'guideNumber', header: 'Nº Guia' },
    { key: 'clientName', header: 'Cliente' }, { key: 'address', header: 'Morada' }, { key: 'contact', header: 'Contacto' },
    { key: 'deliveryStatus', header: 'Estado', value: (r) => r.deliveryStatusLabel ?? r.deliveryStatus,
      render: (r) => (r.deliveryStatusLabel ? <span>{r.deliveryStatusLabel}</span> : <StatusBadge status={r.deliveryStatus} />) },
    { key: 'notDeliveredReason', header: 'Motivo' },
  ];
  return (
    <>
      <FilterBar className="mb-3">
        <h2 className="mr-auto text-base font-semibold">Agenda de Entregas</h2>
        <Input type="date" label="Dia" value={day} onChange={(e) => setDay(e.target.value)} containerClassName="w-40" />
        <Select label="Camião" value={truck} onChange={(e) => setTruck(e.target.value)} className="w-56"
          options={[{ value: '', label: 'Todos os camiões' }, ...(vehicles.data ?? []).map((v) => ({ value: String(v.id), label: vehicleLabel(v) }))]} />
        <Button variant="outline" icon={<HiOutlineArrowPath />} onClick={() => void agenda.refetch()}>Actualizar</Button>
        <Button icon={<HiOutlineArrowTopRightOnSquare />} disabled={!sel?.guideId} onClick={() => sel?.guideId && onOpenGuide(sel.guideId)}>Abrir guia</Button>
      </FilterBar>
      <p className="mb-2 text-xs text-muted">
        {rows.length === 0 ? `Sem entregas agendadas para ${fmtDate(day)}.` : `${rows.length} entrega(s) agendada(s) para ${fmtDate(day)}.`}
      </p>
      <DataTable columns={columns} rows={rows} loading={agenda.isLoading} search={false} onRowClick={setSel}
        selectedKey={sel ? `${sel.guideId}-${sel.period}` : null} rowKey={(r) => `${r.guideId}-${r.period}`} />
    </>
  );
}

/* ───────── Agendar entrega ───────── */
export function ScheduleDeliveryModal({ guide, onClose }: { guide: DeliveryGuideDTO | null; onClose: () => void }) {
  const vehicles = useVehicles(!!guide);
  const operational = (vehicles.data ?? []).filter((v) => !v.status || v.status === 'OPERATIONAL');
  const [date, setDate] = useState(tomorrow());
  const [period, setPeriod] = useState('MORNING');
  const [vehicleId, setVehicleId] = useState('');
  useEffect(() => { if (guide) { setDate(tomorrow()); setPeriod('MORNING'); setVehicleId(''); } }, [guide]);
  const save = useAction(() => {
    if (!date) throw new Error('Indique o dia da entrega (aaaa-mm-dd).');
    if (date < today()) throw new Error('O dia da entrega não pode ser anterior a hoje.');
    if (!vehicleId) throw new Error('Escolha o camião. Se a lista está vazia, registe ou ponha operacional uma viatura na Frota.');
    return comercialDeliveryGuidesApi.scheduleDelivery(guide!.id!, { scheduledDate: date, scheduledPeriod: period, vehicleId: Number(vehicleId) });
  }, { success: `Entrega da guia ${guide?.guideNumber} agendada.`, invalidate: INV, onSuccess: onClose });
  return (
    <Modal open={!!guide} onClose={onClose} size="sm" title="Agendar entrega"
      footer={<><Button variant="outline" onClick={onClose}>Cancelar</Button><Button loading={save.isPending} onClick={() => save.mutate()}>Agendar</Button></>}>
      <p className="mb-3 text-sm text-muted">Guia {guide?.guideNumber}</p>
      <div className="form-flow">
        <Input label="Dia da entrega" type="date" required min={today()} value={date} onChange={(e) => setDate(e.target.value)} hint="Não pode ser anterior a hoje." />
        <Select label="Período" value={period} onChange={(e) => setPeriod(e.target.value)} options={PERIODS} />
        <Select label="Camião" required value={vehicleId} onChange={(e) => setVehicleId(e.target.value)} placeholder="Seleccionar…" hint="Só viaturas operacionais da frota."
          options={operational.map((v) => ({ value: String(v.id), label: vehicleLabel(v) }))} />
      </div>
    </Modal>
  );
}

/* ───────── Não entregue ───────── */
export function NotDeliveredModal({ guide, onClose }: { guide: DeliveryGuideDTO | null; onClose: () => void }) {
  const [reason, setReason] = useState('');
  useEffect(() => { if (guide) setReason(''); }, [guide]);
  const save = useAction(() => comercialDeliveryGuidesApi.markNotDelivered(guide!.id!, reason.trim()), {
    success: `Guia ${guide?.guideNumber} marcada como não entregue.`, invalidate: INV, onSuccess: onClose,
  });
  return (
    <Modal open={!!guide} onClose={onClose} size="sm" title="Não entregue"
      footer={<><Button variant="outline" onClick={onClose}>Cancelar</Button><Button variant="danger" loading={save.isPending} disabled={!reason.trim()} onClick={() => save.mutate()}>Registar</Button></>}>
      <p className="mb-3 text-sm text-muted">Guia {guide?.guideNumber}</p>
      <Textarea label="Motivo (até 255 caracteres)" required maxLength={255} value={reason} onChange={(e) => setReason(e.target.value)} />
    </Modal>
  );
}

/* ───────── Registar entrega (prova de entrega) ───────── */
/** Lê uma imagem, reduz para o lado máximo indicado (como o desktop) e devolve base64 PNG/JPEG sem prefixo (byte[] em JSON). */
async function imageToBase64(file: File, maxDim: number): Promise<string> {
  const url = URL.createObjectURL(file);
  try {
    const img = await new Promise<HTMLImageElement>((res, rej) => { const i = new Image(); i.onload = () => res(i); i.onerror = rej; i.src = url; });
    const scale = Math.min(1, maxDim / Math.max(img.width, img.height));
    const c = document.createElement('canvas');
    c.width = Math.round(img.width * scale); c.height = Math.round(img.height * scale);
    c.getContext('2d')!.drawImage(img, 0, 0, c.width, c.height);
    const type = file.type === 'image/png' ? 'image/png' : 'image/jpeg';
    return c.toDataURL(type, 0.85).split(',')[1];
  } finally {
    URL.revokeObjectURL(url);
  }
}

function SignaturePad({ onChange, resetKey }: { onChange: (b64: string | null) => void; resetKey: unknown }) {
  const ref = useRef<HTMLCanvasElement>(null);
  const drawing = useRef(false);
  const dirty = useRef(false);
  const clear = () => {
    const c = ref.current; if (!c) return;
    const ctx = c.getContext('2d')!;
    ctx.fillStyle = '#fff'; ctx.fillRect(0, 0, c.width, c.height);
    dirty.current = false; onChange(null);
  };
  // eslint-disable-next-line react-hooks/exhaustive-deps
  useEffect(clear, [resetKey]);
  const pos = (e: PointerEvent<HTMLCanvasElement>) => {
    const r = e.currentTarget.getBoundingClientRect();
    return [(e.clientX - r.left) * (e.currentTarget.width / r.width), (e.clientY - r.top) * (e.currentTarget.height / r.height)] as const;
  };
  return (
    <div>
      <canvas ref={ref} width={600} height={200} className="w-full touch-none rounded-lg border border-slate-300 bg-white dark:border-slate-600"
        onPointerDown={(e) => { drawing.current = true; e.currentTarget.setPointerCapture(e.pointerId); const ctx = e.currentTarget.getContext('2d')!; const [x, y] = pos(e); ctx.beginPath(); ctx.moveTo(x, y); }}
        onPointerMove={(e) => { if (!drawing.current) return; const ctx = e.currentTarget.getContext('2d')!; ctx.lineWidth = 2.5; ctx.lineCap = 'round'; ctx.strokeStyle = '#0f172a'; const [x, y] = pos(e); ctx.lineTo(x, y); ctx.stroke(); dirty.current = true; }}
        onPointerUp={(e) => { drawing.current = false; if (dirty.current) onChange(e.currentTarget.toDataURL('image/png').split(',')[1]); }} />
      <div className="mt-1 flex justify-end"><Button size="xs" variant="ghost" onClick={clear}>Limpar assinatura</Button></div>
    </div>
  );
}

export function ConfirmDeliveryModal({ guide, onClose }: { guide: DeliveryGuideDTO | null; onClose: () => void }) {
  const [name, setName] = useState('');
  const [doc, setDoc] = useState('');
  const [drawn, setDrawn] = useState<string | null>(null);
  const [sigImage, setSigImage] = useState<string | null>(null);
  const [photo, setPhoto] = useState<string | null>(null);
  useEffect(() => { if (guide) { setName(''); setDoc(''); setSigImage(null); setPhoto(null); } }, [guide]);
  const pick = async (f: File | undefined, max: number, set: (v: string | null) => void) => {
    if (!f) return;
    try { set(await imageToBase64(f, max)); } catch { toast.error('Não foi possível ler a imagem.'); }
  };
  const save = useAction(() => {
    const n = name.trim();
    if (n.length < 2 || n.length > 120) throw new Error('Indique o nome de quem recebeu (2 a 120 caracteres).');
    if (doc.trim().length > 40) throw new Error('O documento tem no máximo 40 caracteres.');
    return comercialDeliveryGuidesApi.confirmDelivery(guide!.id!, { receiverName: n, receiverDocument: doc.trim() || null, signature: drawn ?? sigImage, photo });
  }, { success: `Entrega da guia ${guide?.guideNumber} registada.`, invalidate: INV, onSuccess: onClose });
  return (
    <Modal open={!!guide} onClose={onClose} size="md" title="Registar entrega"
      footer={<><Button variant="outline" onClick={onClose}>Cancelar</Button><Button variant="success" loading={save.isPending} onClick={() => save.mutate()}>Registar</Button></>}>
      <p className="mb-3 text-sm text-muted">Guia {guide?.guideNumber} — prova de entrega</p>
      <div className="form-flow">
        <Input label="Recebido por" required maxLength={120} value={name} onChange={(e) => setName(e.target.value)} />
        <Input label="Documento (BI / NUIT)" maxLength={40} value={doc} onChange={(e) => setDoc(e.target.value)} />
        <div>
          <span className="mb-1 block text-xs font-medium text-slate-600 dark:text-slate-300">Assinatura</span>
          <SignaturePad resetKey={guide?.id} onChange={setDrawn} />
          <div className="mt-1"><FileButton size="xs" variant="ghost" icon={<HiOutlinePhoto />} accept="image/png,image/jpeg" onFile={(f) => void pick(f, 600, setSigImage)}>Assinatura a partir de imagem</FileButton></div>
          {sigImage && !drawn && <span className="text-xs text-emerald-600">Assinatura importada.</span>}
        </div>
        <div><FileButton size="sm" variant="outline" icon={<HiOutlineCamera />} accept="image/png,image/jpeg" onFile={(f) => void pick(f, 1024, setPhoto)}>Foto da entrega</FileButton>
          <span className="ml-2 text-xs text-muted">{photo ? 'Foto anexada' : 'Sem foto'}</span></div>
      </div>
    </Modal>
  );
}

/* ───────── Devolução na obra ───────── */
export function SiteReturnModal({ guide, onClose }: { guide: DeliveryGuideDTO | null; onClose: () => void }) {
  const full = useApi(['comercial', 'guides', 'detail', guide?.id], () => comercialDeliveryGuidesApi.getDeliveryGuideById(guide!.id!), { enabled: !!guide });
  const [reason, setReason] = useState('');
  const products = useProducts();
  const [qty, setQty] = useState<Record<number, string>>({});
  useEffect(() => { if (guide) { setReason(''); setQty({}); } }, [guide]);
  const save = useAction(() => {
    const r = reason.trim();
    if (!r || r.length > 255) throw new Error('Indique o motivo da devolução (até 255 caracteres).');
    const lines = [];
    for (const l of full.data?.lines ?? []) {
      const q = toNum(qty[l.id!]);
      if (q < 0 || q > (l.quantity ?? 0)) throw new Error(`A quantidade devolvida de ${l.productName} vai de 0 a ${fmtNumber(l.quantity)}.`);
      if (q > 0) lines.push({ guideLineId: l.id, quantity: q });
    }
    if (lines.length === 0) throw new Error('Indique pelo menos uma linha com quantidade devolvida.');
    return comercialDeliveryGuidesApi.registerSiteReturn(guide!.id!, { reason: r, lines });
  }, { success: `Devolução da guia ${guide?.guideNumber} registada: a caminho do armazém.`, invalidate: INV, onSuccess: onClose });
  return (
    <Modal open={!!guide} onClose={onClose} size="lg" title="Devolução na obra"
      footer={<><Button variant="outline" onClick={onClose}>Cancelar</Button><Button loading={save.isPending} onClick={() => save.mutate()}>Registar</Button></>}>
      <p className="mb-3 text-sm text-muted">Guia {guide?.guideNumber} — o stock só volta quando chegar ao armazém</p>
      <Input label="Motivo" required maxLength={255} hint="Porque o material voltou (até 255 caracteres)." value={reason} onChange={(e) => setReason(e.target.value)} />
      <div className="mt-3">
        {full.isLoading ? <Loading /> : (
          <LinesTable headers={['Produto', 'Lote', 'Entregue', 'Devolvida']}
            rows={(full.data?.lines ?? []).map((l) => [l.productName, l.batchNumber ?? '—', fmtNumber(l.quantity),
              <PackagingCountCell key="q" label={`Devolvido de ${l.productName}`} composition={compositionOf(products.data?.find((p) => p.id === l.productId) ?? { unitsPerBox: l.unitsPerBox })}
                value={qty[l.id!] ?? ''} onChange={(units) => setQty({ ...qty, [l.id!]: units })} />])} />
        )}
      </div>
    </Modal>
  );
}

/* ───────── Receber devolução no armazém ───────── */
export function ReceiveSiteReturnModal({ guide, onClose }: { guide: DeliveryGuideDTO | null; onClose: () => void }) {
  const returns = useApi(['comercial', 'guides', 'site-returns', guide?.id], () => comercialDeliveryGuidesApi.siteReturns(guide!.id!), { enabled: !!guide });
  const pending = (returns.data ?? []).find((r) => r.status === 'PENDING_RECEIPT');
  const receive = useAction(() => comercialDeliveryGuidesApi.receiveSiteReturn(pending!.id!), {
    invalidate: [...INV, ['comercial', 'credit-notes']],
    onSuccess: (r) => {
      if (r.creditNoteIssue && r.creditNoteIssue.trim()) {
        toastWarning(`O stock voltou, mas a nota de crédito não foi criada: ${r.creditNoteIssue} Trate a nota à mão.`, 8000);
      } else {
        const base = `Devolução da guia ${r.guideNumber} recebida no armazém: stock reposto.`;
        toast.success(r.creditNoteNumber ? `${base} Nota de crédito ${r.creditNoteNumber} pendente de aprovação.` : base);
      }
      onClose();
    },
  });
  return (
    <Modal open={!!guide} onClose={onClose} size="md" title="Receber devolução"
      footer={<><Button variant="outline" onClick={onClose}>Cancelar</Button>
        <Button variant="success" loading={receive.isPending} disabled={!pending} onClick={() => receive.mutate()}>Receber devolução</Button></>}>
      {returns.isLoading ? <Loading /> : !pending
        ? <p className="text-sm text-amber-600">A guia {guide?.guideNumber} não tem devolução na obra por receber no armazém.</p>
        : <>
          <p className="mb-3 text-sm">Receber no armazém a devolução da guia {pending.guideNumber}? O stock volta:</p>
          <LinesTable headers={['Produto', 'Lote', 'Quantidade']} rows={(pending.lines ?? []).map((l) => [l.productName, l.batchNumber ?? '—', fmtNumber(l.quantity)])} />
          <p className="mt-2 text-xs text-muted">Motivo: {pending.reason ?? '—'} · Registada por {pending.registeredBy ?? '—'}</p>
        </>}
    </Modal>
  );
}
