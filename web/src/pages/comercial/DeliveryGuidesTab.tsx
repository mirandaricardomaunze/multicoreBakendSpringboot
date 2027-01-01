/**
 * Guias de Remessa — DeliveryGuidesPanel + DeliveryGuidesOperationsCoordinator + StandaloneDeliveryGuideDialog
 * + DeliveryGuideBillingAction do desktop.
 */
import { useEffect, useMemo, useState } from 'react';
import toast from 'react-hot-toast';
import {
  HiOutlineArrowPath, HiOutlinePlus, HiOutlineCube, HiOutlinePrinter, HiOutlineNoSymbol, HiOutlineXMark, HiOutlineCheck,
  HiOutlineBanknotes, HiOutlineTrash, HiOutlineMagnifyingGlass, HiOutlineCalendarDays, HiOutlineClipboardDocumentCheck,
  HiOutlineExclamationTriangle, HiOutlineArrowUturnLeft, HiOutlineBuildingStorefront, HiOutlineTruck,
} from 'react-icons/hi2';
import {
  Button, ConfirmDialog, DataTable, DetailList, Input, Loading, Modal, ReasonDialog, SearchInput, Select, StatusBadge, Tabs, Textarea, type Column, SelectionBar, FilterBar,
} from '@/components/ui';
import { useAction, useApi } from '@/hooks/api';
import { useSelfApproval } from '@/hooks/useAccess';
import { comercialDeliveryGuidesApi } from '@/api/modules/comercialDeliveryGuides';
import { fmtDateTime, fmtMoney, fmtNumber } from '@/lib/format';
import type { DeliveryGuideDTO, ProductDTO } from '@/contracts/generated';
import { ProductLookupModal, toNum, useIsManager, useSensitivePrint, type CommercialLookups } from './shared';
import { PERIOD_OPTIONS, inPeriod } from '@/lib/period';
import {
  ConfirmDeliveryModal, DeliveryAgendaView, NotDeliveredModal, ReceiveSiteReturnModal, ScheduleDeliveryModal, SiteReturnModal,
} from './DeliverySchedule';
import { LinesTable } from './OrderDialogs';

const INV = [['comercial', 'guides'], ['comercial', 'orders'], ['comercial', 'invoices'], ['comercial', 'agenda']];
const blank = (v?: string | null) => (v && v.trim() ? v : '—');

/** DeliveryGuidesTabs: "Guias de remessa" + "Agenda de Entregas". */
export default function DeliveryGuidesTab({ lookups }: { lookups: CommercialLookups }) {
  const [sub, setSub] = useState('guias');
  const [focusGuide, setFocusGuide] = useState<number | null>(null);
  return (
    <>
      <Tabs className="mb-3" active={sub} onChange={setSub} tabs={[
        { id: 'guias', label: 'Guias de remessa', icon: <HiOutlineTruck /> },
        { id: 'agenda', label: 'Agenda de Entregas', icon: <HiOutlineCalendarDays /> },
      ]} />
      {sub === 'guias'
        ? <GuidesList lookups={lookups} focusGuide={focusGuide} />
        : <DeliveryAgendaView onOpenGuide={(id) => { setFocusGuide(id); setSub('guias'); }} />}
    </>
  );
}

function GuidesList({ lookups, focusGuide }: { lookups: CommercialLookups; focusGuide: number | null }) {
  const list = useApi(['comercial', 'guides'], comercialDeliveryGuidesApi.getDeliveryGuidesByCompany);
  const [q, setQ] = useState('');
  const [bu, setBu] = useState('');
  const [status, setStatus] = useState('');
  const [period, setPeriod] = useState('');
  const manager = useIsManager();
  const [sel, setSel] = useState<DeliveryGuideDTO | null>(null);
  const ownGuide = useSelfApproval()(sel?.createdBy);
  const [details, setDetails] = useState<number | null>(null);
  const [delivery, setDelivery] = useState<{ kind: 'schedule' | 'confirm' | 'not' | 'return' | 'receive'; guide: DeliveryGuideDTO } | null>(null);
  // "Abrir guia" na agenda: seleccionar a guia na lista (DeliveryAgendaPanel → DeliveryGuidesPanel.select).
  useEffect(() => {
    if (focusGuide == null || !list.data) return;
    const g = list.data.find((x) => x.id === focusGuide);
    if (g) { setSel(g); setQ(g.guideNumber ?? ''); }
  }, [focusGuide, list.data]);
  const [standalone, setStandalone] = useState(false);
  const [confirm, setConfirm] = useState<'approve' | 'cancel' | 'bill' | null>(null);
  const [rejecting, setRejecting] = useState(false);
  const sp = useSensitivePrint();

  const buNames = useMemo(() => [...new Set((list.data ?? []).map((g) => g.businessUnitName).filter(Boolean) as string[])].sort(), [list.data]);
  const rows = useMemo(() => (list.data ?? []).filter((g) => {
    if (bu && (g.businessUnitName || '—') !== bu) return false;
    if (status && g.status !== status) return false;
    if (!inPeriod(g.guideDate, period)) return false;
    const t = q.trim().toLowerCase();
    return !t || [g.guideNumber, g.orderNumber, g.clientName, g.vehicle].some((v) => (v ?? '').toLowerCase().includes(t));
  }), [list.data, bu, status, period, q]);

  type Op = 'approve' | 'cancel' | 'bill' | 'reject';
  const op = useAction(async ({ kind, reason }: { kind: Op; reason?: string }): Promise<string> => {
    const id = sel!.id!;
    const n = sel!.guideNumber;
    if (kind === 'approve') { await comercialDeliveryGuidesApi.approveDeliveryGuide(id); return `Guia ${n} aprovada; stock expedido.`; }
    if (kind === 'cancel') { await comercialDeliveryGuidesApi.cancelDeliveryGuide(id); return `Guia ${n} cancelada.`; }
    if (kind === 'reject') { await comercialDeliveryGuidesApi.rejectDeliveryGuide(id, reason ?? ''); return `Guia ${n} rejeitada.`; }
    const inv = await comercialDeliveryGuidesApi.billDeliveryGuide(id);
    return `Guia ${n} faturada · fatura ${inv.invoiceNumber} (${fmtMoney(inv.totalAmount)}).`;
  }, { success: (m) => m, invalidate: INV, onSuccess: () => { setConfirm(null); setRejecting(false); setSel(null); } });

  const columns: Column<DeliveryGuideDTO>[] = [
    { key: 'guideNumber', header: 'Nº Guia' },
    { key: 'guideDate', header: 'Data', render: (g) => fmtDateTime(g.guideDate) },
    { key: 'orderNumber', header: 'Encomenda', value: (g) => g.orderNumber ?? 'Guia avulsa' },
    { key: 'clientName', header: 'Cliente' },
    { key: 'warehouseName', header: 'Armazém', wideOnly: true },
    { key: 'responsible', header: 'Responsável', wideOnly: true, value: (g) => blank(g.responsible) },
    { key: 'vehicle', header: 'Viatura', wideOnly: true, value: (g) => blank(g.vehicle) },
    { key: 'totalAmount', header: 'Total', align: 'right', value: (g) => g.totalAmount, render: (g) => fmtMoney(g.totalAmount) },
    { key: 'status', header: 'Estado', value: (g) => g.status, render: (g) => <StatusBadge status={g.status} /> },
    { key: 'bu', header: 'Negócio', wideOnly: true, value: (g) => g.businessUnitName || '—' },
    { key: 'invoiceNumber', header: 'Fatura', value: (g) => blank(g.invoiceNumber) },
  ];
  const s = sel?.status;
  return (
    <>
      {/* The tab label already names the screen: the title stays for screen readers and its buttons join the filter bar, so the table starts higher (WEB_UI_CONSISTENCY_SPEC §5). */}
      <h2 className="sr-only">Guias de Remessa</h2>
      <FilterBar className="mb-3" actions={<>
          <Button variant="outline" icon={<HiOutlineArrowPath />} onClick={() => void list.refetch()}>Actualizar</Button>
          <Button variant="success" icon={<HiOutlinePlus />} onClick={() => setStandalone(true)}>Nova guia avulsa</Button>
          <SelectionBar inline primary={<Button size="sm" variant="primary" disabled={!sel || s !== 'APPROVED' || !!sel.invoiceNumber} icon={<HiOutlineBanknotes />} onClick={() => setConfirm('bill')}>Faturar</Button>} label={sel ? <>Seleccionada: <b>{sel.guideNumber}</b></> : 'Seleccione uma guia na tabela.'}>
            <Button size="sm" variant="outline" disabled={!sel} icon={<HiOutlineCube />} onClick={() => setDetails(sel!.id!)}>Ver caixas e unidades</Button>
            <Button size="sm" variant="outline" disabled={!sel} icon={<HiOutlinePrinter />}
              onClick={() => void sp.print('DELIVERY_GUIDE', sel!.id!, `Guia de remessa ${sel!.guideNumber}`, () => comercialDeliveryGuidesApi.renderDeliveryGuide(sel!.id!), () => void list.refetch())}>Imprimir</Button>
            {/* A seller issues, invoices and prints guides (decision 2026-12-31); deciding and the delivery stay with managers. */}
            {manager && <>
            <Button size="sm" variant="outline" disabled={!sel || s !== 'PENDING_APPROVAL'} icon={<HiOutlineNoSymbol />} onClick={() => setConfirm('cancel')}>Cancelar</Button>
            <Button size="sm" variant="outline" disabled={!sel || s !== 'PENDING_APPROVAL'} disabledReason={ownGuide} icon={<HiOutlineXMark />} onClick={() => setRejecting(true)}>Rejeitar</Button>
            <Button size="sm" variant="secondary" disabled={!sel || s !== 'PENDING_APPROVAL'} disabledReason={ownGuide} icon={<HiOutlineCheck />} onClick={() => setConfirm('approve')}>Aprovar</Button>
            <span className="mx-1 h-5 w-px bg-slate-300 dark:bg-slate-600" />
            <span className="text-xs font-medium text-muted">Entrega:</span>
            <Button size="sm" variant="outline" disabled={!sel} icon={<HiOutlineCalendarDays />} onClick={() => setDelivery({ kind: 'schedule', guide: sel! })}>Agendar entrega</Button>
            <Button size="sm" variant="outline" disabled={!sel} icon={<HiOutlineClipboardDocumentCheck />} onClick={() => setDelivery({ kind: 'confirm', guide: sel! })}>Registar entrega</Button>
            <Button size="sm" variant="outline" disabled={!sel} icon={<HiOutlineExclamationTriangle />} onClick={() => setDelivery({ kind: 'not', guide: sel! })}>Não entregue</Button>
            <Button size="sm" variant="outline" disabled={!sel} icon={<HiOutlineArrowUturnLeft />} onClick={() => setDelivery({ kind: 'return', guide: sel! })}>Devolução na obra</Button>
            <Button size="sm" variant="outline" disabled={!sel} icon={<HiOutlineBuildingStorefront />} onClick={() => setDelivery({ kind: 'receive', guide: sel! })}>Receber devolução</Button>
            </>}
          </SelectionBar>
      </>}>
        <SearchInput value={q} onChange={setQ} placeholder="Nº guia, encomenda, cliente ou viatura…" className="w-72" />
        <Select value={status} onChange={(e) => setStatus(e.target.value)} className="w-48"
          options={[{ value: '', label: 'Todos os estados' }, { value: 'PENDING_APPROVAL', label: 'Pendente de aprovação' }, { value: 'APPROVED', label: 'Aprovado' },
            { value: 'REJECTED', label: 'Rejeitado' }, { value: 'CANCELLED', label: 'Cancelado' }]} />
        <Select value={bu} onChange={(e) => setBu(e.target.value)} className="w-44" options={[{ value: '', label: 'Todos os negócios' }, ...buNames.map((b) => ({ value: b, label: b }))]} />
        <Select value={period} onChange={(e) => setPeriod(e.target.value)} className="w-44" options={PERIOD_OPTIONS} />
      </FilterBar>
      <DataTable columns={columns} rows={rows} loading={list.isLoading} search={false} onRowClick={setSel} selectedKey={sel?.id ?? null} rowKey={(g) => g.id!} />

      <ConfirmDialog open={confirm === 'approve'} tone="success" title="Aprovar Guia" confirmLabel="Aprovar" loading={op.isPending}
        message={`Aprovar a guia ${sel?.guideNumber}? O stock sai do armazém ${sel?.warehouseName ?? ''} nesta aprovação.`}
        onClose={() => setConfirm(null)} onConfirm={() => op.mutate({ kind: 'approve' })} />
      <ConfirmDialog open={confirm === 'cancel'} title="Cancelar Guia" confirmLabel="Cancelar Guia" loading={op.isPending}
        message={`Cancelar a guia ${sel?.guideNumber}? A encomenda volta a ficar faturável.`} onClose={() => setConfirm(null)} onConfirm={() => op.mutate({ kind: 'cancel' })} />
      <ConfirmDialog open={confirm === 'bill'} tone="primary" title="Faturar Guia" confirmLabel="Faturar" loading={op.isPending}
        message={`Emitir a fatura da guia ${sel?.guideNumber}? O stock já saiu na aprovação da guia; a fatura não volta a movimentá-lo.`}
        onClose={() => setConfirm(null)} onConfirm={() => op.mutate({ kind: 'bill' })} />
      <ReasonDialog open={rejecting} title={`Rejeitar Guia ${sel?.guideNumber ?? ''}`} label="Motivo da rejeição" confirmLabel="Rejeitar" loading={op.isPending}
        onClose={() => setRejecting(false)} onConfirm={(r) => op.mutate({ kind: 'reject', reason: r })} />
      <GuideDetailsModal id={details} onClose={() => setDetails(null)} />
      <StandaloneGuideModal open={standalone} lookups={lookups} onClose={() => setStandalone(false)} />
      <ScheduleDeliveryModal guide={delivery?.kind === 'schedule' ? delivery.guide : null} onClose={() => setDelivery(null)} />
      <ConfirmDeliveryModal guide={delivery?.kind === 'confirm' ? delivery.guide : null} onClose={() => setDelivery(null)} />
      <NotDeliveredModal guide={delivery?.kind === 'not' ? delivery.guide : null} onClose={() => setDelivery(null)} />
      <SiteReturnModal guide={delivery?.kind === 'return' ? delivery.guide : null} onClose={() => setDelivery(null)} />
      <ReceiveSiteReturnModal guide={delivery?.kind === 'receive' ? delivery.guide : null} onClose={() => setDelivery(null)} />
      {sp.dialog}
    </>
  );
}

function GuideDetailsModal({ id, onClose }: { id: number | null; onClose: () => void }) {
  const q = useApi(['comercial', 'guides', 'detail', id], () => comercialDeliveryGuidesApi.getDeliveryGuideById(id!), { enabled: id != null });
  const g = q.data;
  return (
    <Modal open={id != null} onClose={onClose} size="xl" title={g ? `Guia ${g.guideNumber}` : 'Guia de remessa'} footer={<Button onClick={onClose}>Fechar</Button>}>
      {!g ? <Loading /> : (
        <div className="space-y-3">
          <DetailList items={[['Cliente', g.clientName], ['Encomenda', g.orderNumber ?? 'Guia avulsa'], ['Armazém', g.warehouseName], ['Estado', <StatusBadge status={g.status} />],
            ['Responsável', g.responsible], ['Viatura', g.vehicle], ['Aprovada por', g.approvedBy], ['Aprovada em', fmtDateTime(g.approvedAt)],
            ['Motivo de rejeição', g.rejectionReason], ['Fatura', g.invoiceNumber], ['Observações', g.notes], ['Total', fmtMoney(g.totalAmount)]]} />
          <LinesTable headers={['Produto', 'Quantidade', 'Composição', 'Valor Unit.', 'Total', 'Peso kg', '% Qtd', '% Peso']}
            rows={(g.lines ?? []).map((l) => {
              const per = Math.max(1, l.unitsPerBox);
              const boxes = Math.floor((l.quantity ?? 0) / per);
              const units = (l.quantity ?? 0) - boxes * per;
              return [l.productName, fmtNumber(l.quantity), per > 1 ? `${boxes} cx × ${per} + ${fmtNumber(units)} un.` : `${fmtNumber(l.quantity)} un.`,
                fmtMoney(l.unitPrice), fmtMoney(l.lineTotal), fmtNumber(l.lineGrossWeightKg),
                l.quantityPercentage != null ? `${fmtNumber(l.quantityPercentage)}%` : '—', l.weightPercentage != null ? `${fmtNumber(l.weightPercentage)}%` : '—'];
            })} />
        </div>
      )}
    </Modal>
  );
}

function StandaloneGuideModal({ open, lookups, onClose }: { open: boolean; lookups: CommercialLookups; onClose: () => void }) {
  const [clientId, setClientId] = useState('');
  const [warehouseId, setWarehouseId] = useState('');
  const [responsible, setResponsible] = useState('');
  const [vehicle, setVehicle] = useState('');
  const [notes, setNotes] = useState('');
  const [lines, setLines] = useState<Array<{ product: ProductDTO; qty: string }>>([]);
  const [lookup, setLookup] = useState(false);
  const reset = () => { setClientId(''); setWarehouseId(''); setResponsible(''); setVehicle(''); setNotes(''); setLines([]); };
  const create = useAction(() => {
    if (!clientId) throw new Error('Seleccione o cliente.');
    if (!warehouseId) throw new Error('Seleccione o armazém de saída.');
    if (!responsible.trim()) throw new Error('O responsável é obrigatório.');
    if (!vehicle.trim()) throw new Error('A viatura / matrícula é obrigatória.');
    if (lines.length === 0) throw new Error('Adicione pelo menos um artigo.');
    if (lines.some((l) => toNum(l.qty) <= 0)) throw new Error('Todas as quantidades devem ser positivas.');
    return comercialDeliveryGuidesApi.createStandaloneDeliveryGuide({
      clientId: Number(clientId), warehouseId: Number(warehouseId), responsible: responsible.trim(), vehicle: vehicle.trim(),
      notes: notes.trim() || null, lines: lines.map((l) => ({ productId: l.product.id, quantity: toNum(l.qty) })),
    });
  }, { success: (g) => `Guia ${g.guideNumber} criada e submetida para aprovação.`, invalidate: INV, onSuccess: () => { reset(); onClose(); } });
  const total = lines.reduce((a, l) => a + (l.product.unitPrice ?? 0) * toNum(l.qty) * (1 + (l.product.taxRate ?? 0.16)), 0);
  return (
    <Modal open={open} onClose={onClose} size="lg" title="Nova guia avulsa"
      footer={<><Button variant="outline" onClick={onClose}>Cancelar</Button><Button loading={create.isPending} onClick={() => create.mutate()}>Criar guia</Button></>}>
      <div className="form-flow">
        <Select label="Cliente" required value={clientId} placeholder="Seleccionar…" onChange={(e) => setClientId(e.target.value)}
          options={lookups.clients.map((c) => ({ value: String(c.id), label: c.name ?? '' }))} />
        <Select label="Armazém de saída" required value={warehouseId} placeholder="Seleccionar…" onChange={(e) => setWarehouseId(e.target.value)}
          options={lookups.warehouses.map((w) => ({ value: String(w.id), label: w.name ?? '' }))} />
        <Input label="Responsável" required value={responsible} onChange={(e) => setResponsible(e.target.value)} />
        <Input label="Viatura / Matrícula" required value={vehicle} onChange={(e) => setVehicle(e.target.value)} />
      </div>
      <Textarea label="Observações" value={notes} onChange={(e) => setNotes(e.target.value)} containerClassName="mt-3" />
      <div className="mb-2 mt-4 flex flex-wrap items-center justify-between gap-x-3 gap-y-2">
        <h4 className="text-sm font-semibold">Artigos</h4>
        <Button size="sm" variant="outline" icon={<HiOutlineMagnifyingGlass />} onClick={() => setLookup(true)}>Adicionar produto</Button>
      </div>
      <LinesTable headers={['Produto', 'Qtd', 'Referência', 'Cód. barras', 'Valor unit.', 'IVA', '']}
        rows={lines.map((l, i) => [l.product.name,
          <Input key="q" type="number" min={0} step="any" className="w-24" value={l.qty} onChange={(e) => setLines(lines.map((x, j) => (j === i ? { ...x, qty: e.target.value } : x)))} />,
          l.product.reference ?? l.product.sku, l.product.barcode, fmtMoney(l.product.unitPrice), `${Math.round((l.product.taxRate ?? 0.16) * 100)}%`,
          <Button key="r" size="xs" variant="ghost" icon={<HiOutlineTrash className="text-red-500" />} onClick={() => setLines(lines.filter((_, j) => j !== i))} />])} />
      <div className="mt-2 text-right text-sm font-semibold">Total estimado: {fmtMoney(total)}</div>
      <ProductLookupModal open={lookup} onClose={() => setLookup(false)} onPick={(ps) => {
        const next = [...lines];
        ps.forEach((p) => { if (!next.some((l) => l.product.id === p.id)) next.push({ product: p, qty: '1' }); else toast(`${p.name} já está na guia.`); });
        setLines(next); setLookup(false);
      }} />
    </Modal>
  );
}
