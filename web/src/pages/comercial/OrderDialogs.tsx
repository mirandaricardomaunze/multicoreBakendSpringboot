/**
 * Diálogos de encomendas: OrderDetailsDialog, histórico operacional, OrderPickingDialog, conversão em guia,
 * conversão em transferência (OrderToTransferAction / InternalReplenishmentActions), aprovação/rejeição,
 * CancelOrderDialog e BillOrderDialog do desktop.
 */
import { useEffect, useMemo, useState, type ReactNode } from 'react';
import toast from 'react-hot-toast';
import { HiOutlinePrinter } from 'react-icons/hi2';
import { Button, DetailList, Input, Loading, Modal, Select, StatusBadge, Textarea } from '@/components/ui';
import { useAction, useApi } from '@/hooks/api';
import { useSelfApproval } from '@/hooks/useAccess';
import { errorText } from '@/api/http';
import { comercialOrdersApi } from '@/api/modules/comercialOrders';
import { comercialDeliveryGuidesApi } from '@/api/modules/comercialDeliveryGuides';
import { fmtDate, fmtDateTime, fmtMoney, fmtNumber } from '@/lib/format';
import { statusLabel } from '@/lib/labels';
import type { InvoiceDTO, OrderDTO, OrderPickingDetailsDTO } from '@/contracts/generated';
import { docRef, openPdf, toNum } from './shared';
import { ORDER_KIND_LABELS } from './OrderEditor';

const INV = [['comercial', 'orders'], ['comercial', 'invoices'], ['comercial', 'guides']];

/* ───────── Ficha completa ───────── */
export function OrderDetailsModal({ orderId, onClose, onPrint }: { orderId: number | null; onClose: () => void; onPrint: (o: OrderDTO) => void }) {
  const q = useApi(['comercial', 'orders', 'detail', orderId], () => comercialOrdersApi.getOrderById(orderId!), { enabled: orderId != null });
  const o = q.data;
  const weight = (o?.lines ?? []).reduce((a, l) => a + (l.lineGrossWeightKg ?? 0), 0);
  return (
    <Modal open={orderId != null} onClose={onClose} size="xl" title={o ? `Encomenda ${o.orderNumber}` : 'Encomenda'}
      footer={<>{o && <Button variant="outline" icon={<HiOutlinePrinter />} onClick={() => onPrint(o)}>Imprimir</Button>}<Button onClick={onClose}>Fechar</Button></>}>
      {q.isLoading || !o ? <Loading /> : (
        <div className="space-y-4">
          <div className="grid grid-cols-2 gap-3 sm:grid-cols-4">
            <Stat label="Valor Total" value={fmtMoney(o.totalAmount)} />
            <Stat label="Estado" value={<StatusBadge status={o.status} />} />
            <Stat label="Peso Bruto" value={`${fmtNumber(weight)} kg`} />
            <Stat label="Origem" value={o.quotationNumber ? `Cotação ${o.quotationNumber}` : 'Venda Directa'} />
          </div>
          <DetailList items={[
            ['Cliente', o.walkInName ? `${o.clientName ?? ''} (${o.walkInName})` : o.clientName],
            ['NUIT', o.clientTaxId], ['Via / Tipo', o.kindLabel ?? (o.kind ? ORDER_KIND_LABELS[o.kind] : '—')],
            ['Armazém Origem', o.warehouseName], ['Armazém destino', o.destinationWarehouseName],
            ['Termos de Pagamento', o.paymentTerms], ['Condições de Entrega Acordadas', o.deliveryTerms ?? 'Entrega standard'],
            ['Entrega Prevista', o.expectedDeliveryDate ? `${fmtDate(o.expectedDeliveryDate)}${o.deliveryOverdue ? ' (em atraso)' : ''}` : 'Não agendada'],
            ['Criada em', fmtDateTime(o.createdAt)], ['Linha de Negócio', o.businessUnitName],
            ['Transferência', o.transferNumber], ['Canal', o.originLabel ?? o.origin],
            ['Contacto', o.contactPhone], ['Morada de entrega', o.deliveryAddress],
            ['Impressão', o.printCount > 0 ? `Documento impresso ${o.printCount} ${o.printCount === 1 ? 'vez' : 'vezes'}` : 'Sem registo de emissão em papel'],
            ['Observações', o.notes],
          ]} />
          <LinesTable headers={['Produto', 'Lote', 'Qtd', 'Peso kg', '% Qtd', '% Peso', 'Preço Unit.', 'Total']}
            rows={(o.lines ?? []).map((l) => [l.productName, l.batchNumber && !l.batchNumber.startsWith('LEGACY') ? l.batchNumber : '—', fmtNumber(l.quantity),
              fmtNumber(l.lineGrossWeightKg), l.quantityPercentage != null ? `${fmtNumber(l.quantityPercentage)}%` : '—',
              l.weightPercentage != null ? `${fmtNumber(l.weightPercentage)}%` : '—', fmtMoney(l.unitPrice), fmtMoney(l.lineTotal)])} />
        </div>
      )}
    </Modal>
  );
}

export function Stat({ label, value }: { label: string; value: ReactNode }) {
  return (
    <div className="rounded-lg border border-hairline p-3">
      <div className="text-xs uppercase text-muted">{label}</div>
      <div className="mt-1 font-semibold">{value}</div>
    </div>
  );
}

export function LinesTable({ headers, rows }: { headers: string[]; rows: ReactNode[][] }) {
  return (
    <div className="overflow-x-auto rounded-lg border border-hairline">
      <table className="min-w-full text-sm">
        <thead className="bg-thead text-xs uppercase text-muted">
          <tr>{headers.map((h) => <th key={h} className="px-3 py-2 text-left font-semibold">{h}</th>)}</tr>
        </thead>
        <tbody className="divide-y divide-hairline">
          {rows.length === 0 && <tr><td colSpan={headers.length} className="py-4 text-center text-xs text-muted">Sem linhas.</td></tr>}
          {rows.map((r, i) => <tr key={i}>{r.map((c, j) => <td key={j} className="whitespace-nowrap px-3 py-1.5">{c ?? '—'}</td>)}</tr>)}
        </tbody>
      </table>
    </div>
  );
}

/* ───────── Histórico operacional ───────── */
export function OrderEventsModal({ order, onClose }: { order: OrderDTO | null; onClose: () => void }) {
  const q = useApi(['comercial', 'orders', 'events', order?.id], () => comercialOrdersApi.getOrderEvents(order!.id!), { enabled: !!order });
  return (
    <Modal open={!!order} onClose={onClose} size="xl" title={`Histórico operacional do pedido ${order?.orderNumber ?? ''}`}>
      {q.isLoading ? <Loading /> : (
        <LinesTable headers={['Data', 'Evento', 'Estado anterior', 'Novo estado', 'Utilizador', 'Perfil', 'Terminal', 'Detalhes']}
          rows={(q.data ?? []).map((e) => [fmtDateTime(e.occurredAt), e.eventType, statusLabel(e.previousStatus), statusLabel(e.newStatus),
            e.actor, e.actorRole, e.terminalName, e.details])} />
      )}
    </Modal>
  );
}

/* ───────── Conferência de separação (OrderPickingDialog) ───────── */
export function OrderPickingModal({ order, onClose }: { order: OrderDTO | null; onClose: () => void }) {
  const [details, setDetails] = useState<OrderPickingDetailsDTO | null>(null);
  const [rows, setRows] = useState<Array<{ confirmed: string; batch: string }>>([]);
  const [notes, setNotes] = useState('');
  const [confirmPartial, setConfirmPartial] = useState(false);
  useEffect(() => {
    setDetails(null); setNotes('');
    if (!order?.id) return;
    comercialOrdersApi.getOrderPickingDetails(order.id).then((d) => {
      setDetails(d);
      setRows((d.lines ?? []).map((l) => ({ confirmed: String(l.confirmedQuantity ?? l.requestedQuantity ?? 0), batch: l.batchNumber ?? '' })));
    }).catch((e) => { toast.error(errorText(e)); onClose(); });
  }, [order?.id, onClose]);

  const confirm = useAction(() => comercialOrdersApi.confirmOrderPicking(order!.id!, {
    orderId: details?.orderId ?? order!.id, terminalName: 'POSTO-WEB', notes: notes.trim(),
    lines: (details?.lines ?? []).map((l, i) => ({ lineId: l.lineId, confirmedQuantity: toNum(rows[i]?.confirmed), batchNumber: rows[i]?.batch || null })),
  }), { success: (o) => `Conferência de separação da encomenda ${o.orderNumber} concluída.`, invalidate: INV, onSuccess: () => { setConfirmPartial(false); onClose(); } });

  const partial = (details?.lines ?? []).some((l, i) => toNum(rows[i]?.confirmed) < (l.requestedQuantity ?? 0));
  return (
    <Modal open={!!order} onClose={onClose} size="xl" title={`Conferência de separação — ${order?.orderNumber ?? ''}`}
      footer={<>
        <Button variant="outline" icon={<HiOutlinePrinter />} onClick={() => order?.id && void openPdf(comercialOrdersApi.printPickingA4(order.id))}>Folha A4 de separação</Button>
        <Button variant="outline" onClick={onClose}>Cancelar</Button>
        <Button variant="success" loading={confirm.isPending} disabled={!details} onClick={() => (partial ? setConfirmPartial(true) : confirm.mutate())}>Concluir separação</Button>
      </>}>
      {!details ? <Loading /> : (
        <div className="space-y-3">
          <DetailList items={[['Cliente', details.clientName], ['Armazém', details.warehouseName], ['Total de itens', fmtNumber(details.totalItems)], ['Caixas', fmtNumber(details.totalBoxes)]]} />
          <div className="overflow-x-auto">
            <table className="min-w-full text-sm">
              <thead className="text-xs uppercase text-muted"><tr>
                {['Estado', 'Cód. Barras', 'Ref.', 'Designação', 'Qtd. Pedida', 'Emb.', 'Cx.', 'Qtd. Conferida', 'Lote'].map((h) => <th key={h} className="px-2 py-2 text-left">{h}</th>)}
              </tr></thead>
              <tbody className="divide-y divide-hairline">
                {(details.lines ?? []).map((l, i) => {
                  const ok = toNum(rows[i]?.confirmed) >= (l.requestedQuantity ?? 0);
                  return (
                    <tr key={l.lineId ?? i}>
                      <td className="px-2">{ok ? <span className="text-emerald-600">Conferido</span> : <span className="text-amber-600">Em falta</span>}</td>
                      <td className="px-2">{l.barcode ?? '—'}</td><td className="px-2">{l.productReference ?? '—'}</td><td className="px-2">{l.productName}</td>
                      <td className="px-2">{fmtNumber(l.requestedQuantity)}</td><td className="px-2">{fmtNumber(l.packagesPerBox)}</td><td className="px-2">{fmtNumber(l.boxes)}</td>
                      <td className="min-w-[7rem] px-2 py-1"><Input type="number" min={0} step="any" value={rows[i]?.confirmed ?? ''} onChange={(e) => setRows(rows.map((r, j) => (j === i ? { ...r, confirmed: e.target.value } : r)))} /></td>
                      <td className="min-w-[8rem] px-2 py-1"><Input value={rows[i]?.batch ?? ''} onChange={(e) => setRows(rows.map((r, j) => (j === i ? { ...r, batch: e.target.value } : r)))} /></td>
                    </tr>
                  );
                })}
              </tbody>
            </table>
          </div>
          <Input label="Observações" value={notes} onChange={(e) => setNotes(e.target.value)} />
        </div>
      )}
      <Modal open={confirmPartial} onClose={() => setConfirmPartial(false)} title="Confirmar Separação Parcial" size="sm"
        footer={<><Button variant="outline" onClick={() => setConfirmPartial(false)}>Cancelar</Button><Button loading={confirm.isPending} onClick={() => confirm.mutate()}>Concluir</Button></>}>
        <p className="text-sm">Existem artigos com quantidade conferida inferior à solicitada. Deseja concluir a separação mesmo assim?</p>
      </Modal>
    </Modal>
  );
}

/* ───────── Converter em Guia de Remessa ───────── */
export function OrderToGuideModal({ order, onClose }: { order: OrderDTO | null; onClose: () => void }) {
  const [responsible, setResponsible] = useState('');
  const [vehicle, setVehicle] = useState('');
  const [notes, setNotes] = useState('');
  useEffect(() => { setResponsible(''); setVehicle(''); setNotes(''); }, [order?.id]);
  const vehicles = useApi(['comercial', 'fleet-vehicles'], comercialDeliveryGuidesApi.listVehicles, { enabled: !!order, staleTime: 60_000 });
  const [fleetId, setFleetId] = useState('');
  useEffect(() => { setFleetId(''); }, [order?.id]);
  const pickVehicle = (id: string) => {
    setFleetId(id);
    const v = (vehicles.data ?? []).find((x) => String(x.id) === id);
    if (!v) return;
    setVehicle(v.licensePlate ?? '');
    if (v.assignedDriverName && v.assignedDriverName.trim()) setResponsible(v.assignedDriverName);
  };
  const create = useAction(() => comercialDeliveryGuidesApi.createDeliveryGuide({
    orderId: order!.id, responsible: responsible.trim(), vehicle: vehicle.trim(), notes: notes.trim() || null,
  }), { success: (g) => `Guia ${g.guideNumber} criada e submetida para aprovação.`, invalidate: INV, onSuccess: onClose });
  return (
    <Modal open={!!order} onClose={onClose} title="Converter em Guia" size="md"
      footer={<><Button variant="outline" onClick={onClose}>Cancelar</Button>
        <Button loading={create.isPending} disabled={!responsible.trim() || !vehicle.trim()} onClick={() => create.mutate()}>Criar Guia</Button></>}>
      <p className="mb-3 text-sm text-muted">Dados de transporte da Guia de Remessa</p>
      <div className="form-flow">
        <DetailList items={[['Encomenda', order?.orderNumber], ['Cliente', order?.clientName], ['Total', fmtMoney(order?.totalAmount)]]} />
        <Select label="Viatura da Frota" value={fleetId} onChange={(e) => pickVehicle(e.target.value)}
          options={[{ value: '', label: '(Viatura externa / digitação manual)' }, ...(vehicles.data ?? []).map((v) => ({
            value: String(v.id),
            label: `${v.licensePlate ?? ''} • ${v.make ?? ''} ${v.model ?? ''}${v.assignedDriverName && v.assignedDriverName.trim() ? ` (${v.assignedDriverName})` : ''}`,
          }))]} />
        <Input label="Responsável pelo transporte" required placeholder="Nome de quem acompanha a expedição" value={responsible} onChange={(e) => setResponsible(e.target.value)} />
        <Input label="Viatura / Matrícula" required placeholder="Matrícula ou identificação da viatura" value={vehicle} onChange={(e) => setVehicle(e.target.value)} />
        <Textarea label="Observações" value={notes} onChange={(e) => setNotes(e.target.value)} />
      </div>
    </Modal>
  );
}

/* ───────── Converter em Transferência (reposição interna) ───────── */
export function OrderToTransferModal({ order, onClose }: { order: OrderDTO | null; onClose: () => void }) {
  const [driver, setDriver] = useState('');
  const [plate, setPlate] = useState('');
  const [responsible, setResponsible] = useState('');
  const [notes, setNotes] = useState('');
  useEffect(() => { setDriver(''); setPlate(''); setResponsible(''); setNotes(''); }, [order?.id]);
  const create = useAction(() => comercialOrdersApi.convertOrderToTransfer(order!.id!, {
    responsible: responsible.trim() || null, vehicle: plate.trim(), notes: notes.trim() || null, driverName: driver.trim(), vehiclePlate: plate.trim(),
  }), { success: (t) => `Transferência ${t.transferNumber ?? ''} criada a partir da encomenda ${order?.orderNumber}.`, invalidate: INV, onSuccess: onClose });
  return (
    <Modal open={!!order} onClose={onClose} title="Converter em Transferência" size="md"
      footer={<><Button variant="outline" onClick={onClose}>Cancelar</Button>
        <Button loading={create.isPending} disabled={!driver.trim() || !plate.trim()} onClick={() => create.mutate()}>Criar Transferência</Button></>}>
      <div className="form-flow">
        <DetailList items={[['Encomenda', order?.orderNumber], ['Origem', order?.warehouseName], ['Destino', order?.destinationWarehouseName]]} />
        <Input label="Motorista" required value={driver} onChange={(e) => setDriver(e.target.value)} />
        <Input label="Matrícula do Veículo" required value={plate} onChange={(e) => setPlate(e.target.value)} />
        <Input label="Responsável" value={responsible} onChange={(e) => setResponsible(e.target.value)} />
        <Textarea label="Observações" value={notes} onChange={(e) => setNotes(e.target.value)} />
      </div>
    </Modal>
  );
}

/* ───────── Aprovação / rejeição de encomenda ───────── */
export function OrderApprovalModal({ order, onClose }: { order: OrderDTO | null; onClose: () => void }) {
  const [mode, setMode] = useState<'approve' | 'reject'>('approve');
  const [text, setText] = useState('');
  const ownOrder = useSelfApproval()(order?.createdBy);
  useEffect(() => { setMode('approve'); setText(''); }, [order?.id]);
  const run = useAction(() => (mode === 'approve'
    ? comercialOrdersApi.approveOrder(order!.id!, text.trim())
    : comercialOrdersApi.rejectOrder(order!.id!, text.trim())), {
    success: mode === 'approve' ? `Encomenda ${order?.orderNumber} aprovada e libertada para o armazém.` : `Encomenda ${order?.orderNumber} rejeitada.`,
    invalidate: INV, onSuccess: onClose,
  });
  return (
    <Modal open={!!order} onClose={onClose} title={`Aprovação de Encomenda — ${order?.orderNumber ?? ''}`} size="sm"
      footer={<><Button variant="outline" onClick={onClose}>Cancelar</Button>
        <Button variant={mode === 'approve' ? 'success' : 'danger'} loading={run.isPending} disabled={!text.trim() && !ownOrder} disabledReason={ownOrder} onClick={() => run.mutate()}>
          {mode === 'approve' ? 'Aprovar Encomenda' : 'Rejeitar Encomenda'}</Button></>}>
      <p className="mb-3 text-sm text-slate-600 dark:text-slate-300">
        A encomenda {order?.orderNumber} está com aprovação pendente (retida por alçada ou risco de crédito/desconto).
        Aprovar liberta a encomenda para separação e faturação; rejeitar cancela-a com motivo registado para auditoria.
      </p>
      {ownOrder && <p className="mb-3 text-sm text-amber-600">{ownOrder}</p>}
      <div className="mb-3 flex gap-2">
        <Button size="sm" variant={mode === 'approve' ? 'success' : 'outline'} disabledReason={ownOrder} onClick={() => setMode('approve')}>Aprovar</Button>
        <Button size="sm" variant={mode === 'reject' ? 'danger' : 'outline'} disabledReason={ownOrder} onClick={() => setMode('reject')}>Rejeitar</Button>
      </div>
      <Textarea label={mode === 'approve' ? 'Justificação da aprovação' : 'Motivo da rejeição'} required value={text} onChange={(e) => setText(e.target.value)} />
    </Modal>
  );
}

/* ───────── Cancelar encomenda (CancelOrderDialog) ───────── */
export function CancelOrderModal({ open, preselect, onClose }: { open: boolean; preselect: OrderDTO | null; onClose: () => void }) {
  const [search, setSearch] = useState('');
  const [selected, setSelected] = useState('');
  const [reason, setReason] = useState('');
  const q = useApi(['comercial', 'orders', 'cancellable', search], () => comercialOrdersApi.searchCancellableOrders(search), { enabled: open });
  useEffect(() => { if (open) { setReason(''); setSearch(''); setSelected(preselect?.id ? String(preselect.id) : ''); } }, [open, preselect?.id]);
  const list = useMemo(() => q.data ?? [], [q.data]);
  useEffect(() => { if (open && !selected && list.length) setSelected(String(list[0].id)); }, [open, list, selected]);
  const target = list.find((o) => String(o.id) === selected);
  const cancel = useAction(() => comercialOrdersApi.cancelOrder(Number(selected), reason.trim()), {
    success: `Encomenda ${target?.orderNumber ?? ''} cancelada.`, invalidate: INV, onSuccess: onClose,
  });
  return (
    <Modal open={open} onClose={onClose} title="Cancelar Encomenda" size="md"
      footer={<><Button variant="outline" onClick={onClose}>Fechar</Button>
        <Button variant="danger" loading={cancel.isPending} disabled={!target || !reason.trim()} onClick={() => cancel.mutate()}>Confirmar</Button></>}>
      <p className="mb-3 text-sm text-muted">Anular uma encomenda pendente. Apenas encomendas ainda não faturadas podem ser canceladas.</p>
      <div className="form-flow">
        <Input label="Pesquisar (nº ou cliente)" value={search} onChange={(e) => setSearch(e.target.value)} />
        <Select label="Encomenda a cancelar" value={selected} onChange={(e) => setSelected(e.target.value)} placeholder={list.length ? undefined : 'Sem encomendas canceláveis'}
          options={list.map((o) => ({ value: String(o.id), label: `${o.orderNumber} — ${o.clientName ?? o.walkInName ?? ''} — ${fmtMoney(o.totalAmount)} (${o.status === 'PENDING_APPROVAL' ? 'por aprovar' : 'aprovada'})` }))} />
        <Textarea label="Motivo do cancelamento" required value={reason} onChange={(e) => setReason(e.target.value)} />
      </div>
    </Modal>
  );
}

/* ───────── Faturar encomenda pendente (BillOrderDialog) ───────── */
export function BillOrderModal({ open, onClose, onBilled }: { open: boolean; onClose: () => void; onBilled: (inv: InvoiceDTO) => void }) {
  const [search, setSearch] = useState('');
  const [selected, setSelected] = useState('');
  const q = useApi(['comercial', 'orders', 'pending', search], () => (search.trim()
    ? comercialOrdersApi.searchPendingOrders(search.trim()) : comercialOrdersApi.getPendingOrdersByCompany()), { enabled: open });
  const list = useMemo(() => q.data ?? [], [q.data]);
  useEffect(() => { if (open) { setSearch(''); setSelected(''); } }, [open]);
  useEffect(() => { if (list.length && !list.some((o) => String(o.id) === selected)) setSelected(String(list[0].id)); }, [list, selected]);
  const order = list.find((o) => String(o.id) === selected);
  const bill = useAction(() => comercialOrdersApi.billOrder(order!.id!), {
    success: (inv) => `${docRef('Fatura', inv.invoiceNumber)} emitida a partir da encomenda ${order?.orderNumber}.`, invalidate: INV,
    onSuccess: (inv) => { onClose(); onBilled(inv); },
  });
  return (
    <Modal open={open} onClose={onClose} title="Faturar Encomenda" size="lg"
      footer={<><Button variant="outline" onClick={onClose}>Cancelar</Button><Button variant="success" loading={bill.isPending} disabled={!order} onClick={() => bill.mutate()}>Faturar</Button></>}>
      <div className="space-y-3">
        <div className="form-flow">
          <Input label="Pesquisar (nº ou cliente)" value={search} onChange={(e) => setSearch(e.target.value)} />
          <Select label="Encomenda a faturar" value={selected} onChange={(e) => setSelected(e.target.value)} placeholder={list.length ? undefined : 'Não há encomendas pendentes para faturar.'}
            options={list.map((o) => ({ value: String(o.id), label: `${o.orderNumber} — ${o.clientName ?? o.walkInName ?? ''}` }))} />
        </div>
        {order && <>
          <DetailList items={[['Encomenda', order.orderNumber], ['Cliente', order.walkInName || order.clientName], ['Data', fmtDateTime(order.createdAt)], ['Total', fmtMoney(order.totalAmount)]]} />
          <LinesTable headers={['Produto', 'Lote', 'Qtd', 'Preço Unit.', 'Total']}
            rows={(order.lines ?? []).map((l) => [l.productName, l.batchNumber ?? '—', fmtNumber(l.quantity), fmtMoney(l.unitPrice), fmtMoney(l.lineTotal)])} />
        </>}
      </div>
    </Modal>
  );
}
