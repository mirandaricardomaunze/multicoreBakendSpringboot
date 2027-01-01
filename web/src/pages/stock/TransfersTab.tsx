/** Transferências entre Armazéns — StockTransferActions, StockTransferEditorForm, StockTransferReceivingDialog. */
import { useMemo, useState } from 'react';
import toast from 'react-hot-toast';
import {
  HiOutlineCheck, HiOutlineClipboardDocumentCheck, HiOutlineClipboardDocumentList, HiOutlineClock, HiOutlineCurrencyDollar, HiOutlineInboxArrowDown,
  HiOutlineNoSymbol, HiOutlinePaperAirplane, HiOutlinePencil, HiOutlinePlus, HiOutlinePrinter, HiOutlineTrash, HiOutlineTruck, HiOutlineXMark, HiOutlineCheckCircle,
} from 'react-icons/hi2';
import { Badge, Button, Checkbox, RowCheckbox, ConfirmDialog, DataTable, Input, KpiCard, Modal, ReasonDialog, Select, Textarea, type Column } from '@/components/ui';
import { useAction, useApi } from '@/hooks/api';
import { useCanChangeRecords, useSelfApproval } from '@/hooks/useAccess';
import { errorText, openBlob } from '@/api/http';
import { stockTransfersApi } from '@/api/modules/stockTransfers';
import type { CreateStockTransferLineRequest, InventoryReceiveStockTransferRequestReceiveLine, StockTransferDTO } from '@/contracts/generated';
import { fmtDateTime, fmtMoney, fmtNumber } from '@/lib/format';
import { PackageQuantityInput, ProductPicker, TRANSFER_STATUS_LABELS, WarehouseSelect, batchNumber, toNum, useCompanyId, useProducts, useWarehouses } from './components';
import { transferDetails } from '@/components/domain/documentDetails';
import { addOrMergeLine, sumQty } from '@/components/domain/lines';

type Action = 'submit' | 'separate' | 'approve' | 'cancel' | 'order';
const tone = (s?: string | null) => {
  if (!s) return 'slate' as const;
  if (/RECEIVED|APPROVED/.test(s)) return 'green' as const;
  if (/REJECT|CANCEL/.test(s)) return 'red' as const;
  if (s === 'IN_TRANSIT') return 'blue' as const;
  return 'amber' as const;
};
const lineValue = (t: StockTransferDTO) => (t.lines ?? []).reduce((a, l) => a + (l.quantity ?? 0) * (l.unitPrice ?? 0), 0);

export default function TransfersTab() {
  const companyId = useCompanyId();
  const q = useApi(['inventory', 'transfers'], () => stockTransfersApi.findByCompany(companyId), { enabled: companyId > 0 });
  const [status, setStatus] = useState('');
  const [bu, setBu] = useState('');
  const [editor, setEditor] = useState<{ id: number | null } | null>(null);
  const [confirm, setConfirm] = useState<{ t: StockTransferDTO; action: Action } | null>(null);
  const [rejecting, setRejecting] = useState<StockTransferDTO | null>(null);
  const [receiving, setReceiving] = useState<StockTransferDTO | null>(null);
  const [askPrint, setAskPrint] = useState<StockTransferDTO | null>(null);
  const selfApproval = useSelfApproval();
  // A seller creates and submits transfers (decision 2026-12-31); editing, separating and deciding stay with managers.
  const decides = useCanChangeRecords();
  const list = q.data ?? [];

  const print = async (t: StockTransferDTO, picking = false) => {
    try { await openBlob(picking ? stockTransfersApi.renderPickingSheet(t.id!) : stockTransfersApi.renderTransfer(t.id!)); } catch (e) { toast.error(errorText(e)); }
  };
  const run = useAction(async ({ t, action }: { t: StockTransferDTO; action: Action }) => {
    switch (action) {
      case 'submit': await stockTransfersApi.submit(t.id!); return `Guia ${t.transferNumber} submetida para separação no armazém.`;
      case 'separate': await stockTransfersApi.completeSeparation(t.id!); return `Separação da guia ${t.transferNumber} concluída · pronta para aprovação.`;
      case 'approve': await stockTransfersApi.approve(t.id!); return t.requiresReceipt
        ? `Guia ${t.transferNumber} aprovada · mercadoria despachada em trânsito para '${t.destinationWarehouseName}'.`
        : `Guia ${t.transferNumber} aprovada · stock movimentado.`;
      case 'cancel': await stockTransfersApi.cancel(t.id!); return `Guia ${t.transferNumber} cancelada.`;
      case 'order': { const o = await stockTransfersApi.recordOrder(t.id!); return `Encomenda ${o.orderNumber} registada para a transferência ${t.transferNumber}.`; }
    }
  }, {
    success: (m) => m, invalidate: [['inventory'], ['stock']],
    onSuccess: () => { const c = confirm; setConfirm(null); if (c?.action === 'approve') setAskPrint(c.t); },
  });
  const reject = useAction(({ t, reason }: { t: StockTransferDTO; reason: string }) => stockTransfersApi.reject(t.id!, reason), {
    success: (t) => `Guia ${t.transferNumber} rejeitada · nenhum stock movimentado.`, invalidate: [['inventory']], onSuccess: () => setRejecting(null),
  });

  const attempt = (t: StockTransferDTO, action: Action) => {
    const s = t.status ?? '';
    if (action === 'submit' && s !== 'DRAFT') return toast('Apenas transferências em rascunho podem ser submetidas.');
    if (action === 'separate' && s !== 'AWAITING_SEPARATION' && s !== 'IN_SEPARATION') return toast(`Apenas transferências a aguardar ou em separação podem ser concluídas. Estado actual: ${TRANSFER_STATUS_LABELS[s] ?? s}`);
    if (action === 'approve' && s !== 'SEPARATED' && s !== 'PENDING_APPROVAL') return toast.error(`A transferência ${t.transferNumber} ainda não tem a separação concluída. Emita a Guia de Separação e marque 'Concluir Separação' antes da aprovação.`);
    if (action === 'cancel') {
      if (s === 'IN_TRANSIT') return toast.error(`A guia ${t.transferNumber} está em trânsito com mercadoria já despachada da origem e não pode ser cancelada.`);
      if (['RECEIVED', 'RECEIVED_WITH_DISCREPANCY', 'APPROVED', 'REJECTED', 'CANCELLED'].includes(s)) return toast('Transferências concluídas, recebidas, rejeitadas ou já canceladas não podem ser canceladas.');
    }
    if (action === 'order' && t.orderId != null) return toast(`A transferência ${t.transferNumber} já tem a encomenda ${t.orderNumber} registada.`);
    setConfirm({ t, action });
  };
  const tryReject = (t: StockTransferDTO) => {
    if (['IN_TRANSIT', 'RECEIVED', 'RECEIVED_WITH_DISCREPANCY'].includes(t.status ?? '')) { toast.error(`A guia ${t.transferNumber} já tem mercadoria despachada e não pode ser rejeitada.`); return; }
    setRejecting(t);
  };
  const tryPrint = (t: StockTransferDTO) => {
    if (!['APPROVED', 'IN_TRANSIT', 'RECEIVED', 'RECEIVED_WITH_DISCREPANCY'].includes(t.status ?? '')) {
      toast('A Guia de Transferência oficial (3 vias) só pode ser emitida após a separação e aprovação. Para conferência física, utilize a Guia de Separação.'); return;
    }
    void print(t);
  };
  const tryReceive = (t: StockTransferDTO) => {
    if (t.status !== 'IN_TRANSIT') { toast.error('Apenas transferências com mercadoria em trânsito podem ter a recepção confirmada no destino.'); return; }
    stockTransfersApi.findById(t.id!).then(setReceiving).catch((e) => toast.error(errorText(e)));
  };

  const confirmText: Record<Action, (t: StockTransferDTO) => [string, string, string]> = {
    submit: (t) => ['Submeter Transferência', `Submeter a guia ${t.transferNumber} para separação no armazém? Depois da submissão, os artigos devem ser separados antes da aprovação final.`, 'Submeter Guia'],
    separate: (t) => ['Concluir separação', `Confirmar que todos os artigos da guia ${t.transferNumber} foram separados e conferidos no armazém? A transferência ficará pronta para aprovação final da gerência.`, 'Concluir Separação'],
    approve: (t) => ['Confirmar Aprovação', t.requiresReceipt
      ? `Aprovar a guia ${t.transferNumber}? O stock vai sair de '${t.originWarehouseName}' e ficar EM TRÂNSITO até que o armazém '${t.destinationWarehouseName}' confirme a recepção física dos artigos.`
      : `Aprovar a guia ${t.transferNumber}? O stock vai sair de '${t.originWarehouseName}' e entrar em '${t.destinationWarehouseName}'.`, 'Aprovar Guia'],
    cancel: (t) => ['Cancelar transferência', `Cancelar a guia ${t.transferNumber}? Esta operação não move stock.`, 'Cancelar Guia'],
    order: (t) => ['Registar Encomenda em Falta', `Deseja registar a encomenda de reposição em falta para a guia ${t.transferNumber}? A mercadoria já mudou de armazém: a encomenda nasce cumprida e não move stock nenhum.`, 'Registar Encomenda'],
  };

  const monthAgo = Date.now() - 30 * 86400000;
  const kpi = {
    sep: list.filter((t) => t.status === 'AWAITING_SEPARATION' || t.status === 'IN_SEPARATION').length,
    // A draft is not submitted yet: it waits for nobody's decision and moved no goods.
    pending: list.filter((t) => ['SEPARATED', 'PENDING_APPROVAL'].includes(t.status ?? '')).length,
    transit: list.filter((t) => t.status === 'IN_TRANSIT').length,
    done: list.filter((t) => ['APPROVED', 'RECEIVED', 'RECEIVED_WITH_DISCREPANCY'].includes(t.status ?? '') && (!t.transferDate || new Date(t.transferDate).getTime() > monthAgo)).length,
    value: list.filter((t) => GOODS_MOVED.includes(t.status ?? '')).reduce((a, t) => a + lineValue(t), 0),
  };
  const bus = [...new Set(list.map((t) => t.businessUnitName).filter((x): x is string => !!x))].sort();
  const rows = useMemo(() => list.filter((t) => (!status || t.status === status) && (!bu || t.businessUnitName === bu)), [list, status, bu]);

  const columns: Column<StockTransferDTO>[] = [
    { key: 'transferNumber', header: 'Nº Guia' },
    { key: 'transferDate', header: 'Data', render: (t) => fmtDateTime(t.transferDate) },
    { key: 'originWarehouseName', header: 'Origem' }, { key: 'destinationWarehouseName', header: 'Destino' },
    { key: 'driver', header: 'Motorista', value: (t) => t.driverName ?? t.responsible ?? '-' },
    { key: 'plate', header: 'Matrícula', value: (t) => t.vehiclePlate ?? t.vehicle ?? '-' },
    { key: 'lines', header: 'Linhas', align: 'right', value: (t) => t.lines?.length ?? 0 },
    { key: 'status', header: 'Estado', render: (t) => <Badge tone={tone(t.status)}>{TRANSFER_STATUS_LABELS[t.status ?? ''] ?? t.status}</Badge> },
    { key: 'businessUnitName', header: 'Negócio', value: (t) => t.businessUnitName || '—' },
    {
      key: 'a', header: '', align: 'right', sortable: false, render: (t) => {
        const s = t.status ?? '';
        return (
          <div className="flex flex-wrap justify-end gap-1">
            <Button size="xs" variant="outline" icon={<HiOutlinePencil />} onClick={() => setEditor({ id: t.id! })}>{s === 'DRAFT' && decides ? 'Editar' : 'Consultar'}</Button>
            {s === 'DRAFT' && <Button size="xs" variant="outline" icon={<HiOutlinePaperAirplane />} onClick={() => attempt(t, 'submit')}>Submeter</Button>}
            {decides && <>
            {(s === 'AWAITING_SEPARATION' || s === 'IN_SEPARATION') && <>
              <Button size="xs" variant="ghost" icon={<HiOutlineClipboardDocumentList />} onClick={() => print(t, true)}>Separação</Button>
              <Button size="xs" variant="outline" icon={<HiOutlineCheckCircle />} onClick={() => attempt(t, 'separate')}>Concluir</Button>
            </>}
            {(s === 'SEPARATED' || s === 'PENDING_APPROVAL') && <Button size="xs" variant="success" icon={<HiOutlineCheck />} disabledReason={selfApproval(t.createdBy)} onClick={() => attempt(t, 'approve')}>Aprovar</Button>}
            {s === 'IN_TRANSIT' && <Button size="xs" variant="success" icon={<HiOutlineInboxArrowDown />} onClick={() => tryReceive(t)}>Receber</Button>}
            </>}
            {['APPROVED', 'IN_TRANSIT', 'RECEIVED', 'RECEIVED_WITH_DISCREPANCY'].includes(s) && <Button size="xs" variant="ghost" icon={<HiOutlinePrinter />} onClick={() => tryPrint(t)} title="Imprimir Guia (3 Vias)" />}
            {decides && ['RECEIVED', 'RECEIVED_WITH_DISCREPANCY', 'APPROVED'].includes(s) && t.orderId == null && <Button size="xs" variant="ghost" icon={<HiOutlineClipboardDocumentCheck />} onClick={() => attempt(t, 'order')} title="Registar Encomenda" />}
            {decides && !['IN_TRANSIT', 'RECEIVED', 'RECEIVED_WITH_DISCREPANCY', 'REJECTED', 'CANCELLED', 'APPROVED'].includes(s) && <>
              <Button size="xs" variant="ghost" icon={<HiOutlineXMark />} disabledReason={selfApproval(t.createdBy)} onClick={() => tryReject(t)} title="Rejeitar" />
              <Button size="xs" variant="ghost" icon={<HiOutlineNoSymbol />} onClick={() => attempt(t, 'cancel')} title="Cancelar" />
            </>}
          </div>
        );
      },
    },
  ];

  const c = confirm ? confirmText[confirm.action](confirm.t) : null;
  return (
    <>
      <div className="mb-5 grid grid-cols-2 gap-3 lg:grid-cols-5">
        <KpiCard label="Aguarda Separação" value={kpi.sep} hint="Picking pendente no armazém" tone="amber" icon={<HiOutlineClipboardDocumentList />} />
        <KpiCard label="Aguarda Decisão" value={kpi.pending} hint="Guias prontas para aprovação" tone="blue" icon={<HiOutlineClock />} />
        <KpiCard label="Em Trânsito" value={kpi.transit} hint="Mercadoria em viagem" tone="blue" icon={<HiOutlineTruck />} />
        <KpiCard label="Concluídas (Mês)" value={kpi.done} hint="Finalizadas no período" tone="green" icon={<HiOutlineCheckCircle />} />
        <KpiCard label="Valor Movimentado" value={fmtMoney(kpi.value)} hint="Total valorizado em mercadoria" tone="slate" icon={<HiOutlineCurrencyDollar />} />
      </div>
      <DataTable details={transferDetails} columns={columns} rows={rows} loading={q.isLoading} searchPlaceholder="Nº guia, armazém, motorista ou matrícula…"
        toolbar={<>
          <Select value={bu} onChange={(e) => setBu(e.target.value)} placeholder="Todos os negócios" options={bus.map((b) => ({ value: b, label: b }))} />
          <Select value={status} onChange={(e) => setStatus(e.target.value)} placeholder="Todos os estados" options={Object.entries(TRANSFER_STATUS_LABELS).map(([v, l]) => ({ value: v, label: l }))} />
          <Button variant="success" icon={<HiOutlineTruck />} onClick={() => setEditor({ id: null })}>Nova Transferência</Button>
        </>} />

      {editor && <TransferEditor id={editor.id} onClose={() => setEditor(null)} />}
      {receiving && <ReceiveModal transfer={receiving} onClose={() => setReceiving(null)} />}
      <ConfirmDialog open={!!confirm} onClose={() => setConfirm(null)} tone={confirm?.action === 'cancel' ? 'danger' : 'primary'} loading={run.isPending}
        title={c?.[0] ?? ''} message={c?.[1]} confirmLabel={c?.[2]} onConfirm={() => confirm && run.mutate(confirm)} />
      <ReasonDialog open={!!rejecting} onClose={() => setRejecting(null)} title={`Rejeitar Guia ${rejecting?.transferNumber ?? ''}`} label="Motivo da rejeição" confirmLabel="Rejeitar"
        loading={reject.isPending} onConfirm={(reason) => rejecting && reject.mutate({ t: rejecting, reason })} />
      <ConfirmDialog open={!!askPrint} onClose={() => setAskPrint(null)} tone="primary" title="Impressão de Guia" confirmLabel="Imprimir"
        message={`Guia ${askPrint?.transferNumber} aprovada. Deseja imprimir a Guia de Transferência Oficial (3 vias) agora?`}
        onConfirm={() => { if (askPrint) void print(askPrint); setAskPrint(null); }} />
    </>
  );
}

interface Line { productId: number | null; quantity: string }

/** Statuses in which the goods have left the origin warehouse. */
const GOODS_MOVED = ['APPROVED', 'IN_TRANSIT', 'RECEIVED', 'RECEIVED_WITH_DISCREPANCY'];

function TransferEditor({ id, onClose }: { id: number | null; onClose: () => void }) {
  const companyId = useCompanyId();
  const warehouses = useWarehouses();
  const products = useProducts();
  const loaded = useApi(['inventory', 'transfer', id], () => stockTransfersApi.findById(id!), { enabled: id != null });
  const t = loaded.data;
  const decides = useCanChangeRecords();
  const editable = id == null || (decides && t?.status === 'DRAFT');
  const [h, setH] = useState<{ origin: number | null; dest: number | null; driver: string; plate: string; responsible: string; vehicle: string; notes: string; requiresReceipt: boolean } | null>(null);
  const [lines, setLines] = useState<Line[] | null>(null);
  const [productId, setProductId] = useState<number | null>(null);
  const [qty, setQty] = useState('');
  const header = h ?? (t ? {
    origin: t.originWarehouseId ?? null, dest: t.destinationWarehouseId ?? null, driver: t.driverName ?? '', plate: t.vehiclePlate ?? '',
    responsible: t.responsible ?? '', vehicle: t.vehicle ?? '', notes: t.notes ?? '', requiresReceipt: t.requiresReceipt,
  } : { origin: null, dest: null, driver: '', plate: '', responsible: '', vehicle: '', notes: '', requiresReceipt: false });
  const rows: Line[] = lines ?? (t?.lines ?? []).map((l) => ({ productId: l.productId ?? null, quantity: String(l.quantity ?? '') }));
  const setHeader = (patch: Partial<typeof header>) => setH({ ...header, ...patch });
  const product = products.data?.find((p) => p.id === productId) ?? null;
  const priceOf = (pid: number | null) => products.data?.find((p) => p.id === pid)?.unitPrice ?? 0;
  const upb = (pid: number | null) => Math.max(1, products.data?.find((p) => p.id === pid)?.unitsPerBox ?? 1);
  const total = rows.reduce((a, l) => a + (toNum(l.quantity) ?? 0) * priceOf(l.productId), 0);

  const save = useAction(() => {
    if (!header.origin || !header.dest) throw new Error('Seleccione os armazéns de origem e destino.');
    if (header.origin === header.dest) throw new Error('O armazém de origem e o de destino devem ser diferentes.');
    if (!header.driver.trim()) throw new Error('O nome do motorista é obrigatório.');
    if (!header.plate.trim()) throw new Error('A matrícula do veículo é obrigatória.');
    if (!rows.length) throw new Error('Adicione pelo menos um produto à transferência.');
    const out: CreateStockTransferLineRequest[] = rows.map((l, i) => {
      if (!l.productId) throw new Error(`Pesquise e seleccione o produto da linha ${i + 1}.`);
      const q = toNum(l.quantity);
      if (q == null || q <= 0) throw new Error(`A quantidade da linha ${i + 1} deve ser superior a zero.`);
      return { productId: l.productId, quantity: q };
    });
    const common = {
      originWarehouseId: header.origin, destinationWarehouseId: header.dest, responsible: header.responsible.trim() || null, vehicle: header.vehicle.trim() || null,
      notes: header.notes.trim() || null, lines: out, driverName: header.driver.trim(), vehiclePlate: header.plate.trim(), requiresReceipt: header.requiresReceipt,
    };
    return id == null ? stockTransfersApi.create({ companyId, ...common }) : stockTransfersApi.update(id, { version: t?.version, ...common });
  }, { success: (s) => `Rascunho ${s.transferNumber} guardado. Submeta-o quando estiver pronto para aprovação.`, invalidate: [['inventory']], onSuccess: onClose });

  const add = () => {
    const q = toNum(qty);
    if (!product) { toast.error('Seleccione um produto.'); return; }
    if (q == null || q <= 0) { toast.error('Indique uma quantidade superior a zero.'); return; }
    setLines(addOrMergeLine(rows, { productId: product.id!, quantity: String(q) }, {
      same: (l) => l.productId === product.id, merge: (l) => ({ ...l, quantity: String(sumQty(l.quantity, q)) }),
      name: product.name ?? undefined, qtyOf: (l) => toNum(l.quantity),
    }));
    setQty('');
  };
  const title = id == null ? 'Nova Transferência — Rascunho' : `${editable ? 'Editar' : 'Consultar'} Transferência ${t?.transferNumber ?? ''}`;
  const wl = warehouses.data ?? [];
  return (
    <Modal open onClose={onClose} title={title} size="full"
      footer={<><span className="mr-auto self-center text-sm">Itens: {rows.length} | Qtd Total: {fmtNumber(rows.reduce((a, l) => a + (toNum(l.quantity) ?? 0), 0))} · <b>Total: {fmtMoney(total)}</b></span>
        <Button variant="outline" onClick={onClose}>Fechar</Button>
        {editable && <Button loading={save.isPending} onClick={() => save.mutate()}>{id == null ? 'Guardar Rascunho' : 'Guardar Alterações'}</Button>}</>}>
      <fieldset disabled={!editable} className="form-flow">
        <WarehouseSelect warehouses={wl} value={header.origin} onChange={(v) => setHeader({ origin: v })} label="Armazém de Origem" required />
        <WarehouseSelect warehouses={wl} value={header.dest} onChange={(v) => setHeader({ dest: v })} label="Armazém de Destino" required />
        <Input label="Motorista" required placeholder="Nome do motorista..." value={header.driver} onChange={(e) => setHeader({ driver: e.target.value })} />
        <Input label="Matrícula" required placeholder="Ex: ABC-123-MC..." value={header.plate} onChange={(e) => setHeader({ plate: e.target.value })} />
        <Input label="Responsável (opcional)" value={header.responsible} onChange={(e) => setHeader({ responsible: e.target.value })} />
        <Input label="Viatura / Modelo" value={header.vehicle} onChange={(e) => setHeader({ vehicle: e.target.value })} />
        <Input label="Observações" containerClassName="field-full" value={header.notes} onChange={(e) => setHeader({ notes: e.target.value })} />
        <div className="field-full"><Checkbox label="Exigir confirmação de recepção no destino (stock em trânsito)" checked={header.requiresReceipt} onChange={(v) => setHeader({ requiresReceipt: v })} disabled={!editable} /></div>
      </fieldset>
      {editable && (
        <div className="mt-4 grid items-end gap-3 rounded-xl border border-hairline p-3 md:grid-cols-[minmax(0,2fr)_minmax(0,2fr)_auto] [&>*]:min-w-0">
          <ProductPicker products={products.data ?? []} value={productId} onChange={(p) => setProductId(p?.id ?? null)} label="Produto" />
          <PackageQuantityInput product={product} value={qty} onChange={setQty} label="Qtd (un)" />
          <Button icon={<HiOutlinePlus />} onClick={add}>Adicionar</Button>
        </div>
      )}
      <div className="mt-3">
        <DataTable search={false} dense rows={rows} rowKey={(_, i) => i} columns={[
          { key: 'p', header: 'Produto', render: (l) => products.data?.find((p) => p.id === l.productId)?.name ?? `#${l.productId}` },
          { key: 'q', header: 'Qtd (un)', render: (l, i) => <Input className="w-28 text-right" disabled={!editable} value={l.quantity} onChange={(e) => setLines(rows.map((r, j) => (j === i ? { ...r, quantity: e.target.value } : r)))} /> },
          { key: 'cx', header: 'Cx.', align: 'right', render: (l) => fmtNumber(Math.round(((toNum(l.quantity) ?? 0) / upb(l.productId)) * 100) / 100) },
          { key: 'v', header: 'Valor', align: 'right', render: (l) => fmtMoney((toNum(l.quantity) ?? 0) * priceOf(l.productId)) },
          ...(t?.lines?.some((l) => l.receivedQuantity != null) ? [{ key: 'r', header: 'Recebido', align: 'right' as const, render: (_l: Line, i: number) => fmtNumber(t?.lines?.[i]?.receivedQuantity) }] : []),
          { key: 'x', header: '', sortable: false, render: (_l, i) => editable && <Button size="xs" variant="ghost" icon={<HiOutlineTrash />} onClick={() => setLines(rows.filter((_, j) => j !== i))} /> },
        ]} />
      </div>
    </Modal>
  );
}

function ReceiveModal({ transfer, onClose }: { transfer: StockTransferDTO; onClose: () => void }) {
  const lines = transfer.lines ?? [];
  const [rows, setRows] = useState(() => lines.map((l) => ({ received: String(l.quantity ?? 0), reason: '', lost: false })));
  const [notes, setNotes] = useState('');
  const set = (i: number, patch: Partial<(typeof rows)[number]>) => setRows(rows.map((r, j) => (j === i ? { ...r, ...patch } : r)));
  const save = useAction(() => {
    const out: InventoryReceiveStockTransferRequestReceiveLine[] = lines.map((l, i) => {
      const sent = l.quantity ?? 0;
      const rec = toNum(rows[i].received) ?? 0;
      if (rec < 0) throw new Error(`Linha '${l.productName}': a quantidade recebida não pode ser negativa.`);
      if (rec > sent) throw new Error(`Linha '${l.productName}': a quantidade recebida (${fmtNumber(rec)}) não pode exceder a quantidade despachada (${fmtNumber(sent)}).`);
      if (rec < sent && !rows[i].reason.trim()) throw new Error(`Linha '${l.productName}': indique o motivo da divergência (falta, avaria ou dano no transporte) para justificar a diferença de ${fmtNumber(sent - rec)} un.`);
      return { lineId: l.id, receivedQuantity: rec, discrepancyReason: rows[i].reason.trim() || null, lostInTransit: rows[i].lost };
    });
    return stockTransfersApi.receive(transfer.id!, notes.trim() || null, out);
  }, {
    success: (r) => (r.status === 'RECEIVED_WITH_DISCREPANCY'
      ? `Recepção da guia ${transfer.transferNumber} confirmada com divergência · quantidades recebidas creditadas em '${transfer.destinationWarehouseName}' e faltas devolvidas à origem '${transfer.originWarehouseName}'.`
      : `Recepção da guia ${transfer.transferNumber} confirmada · stock creditado em '${transfer.destinationWarehouseName}'.`),
    invalidate: [['inventory'], ['stock']], onSuccess: onClose,
  });
  return (
    <Modal open onClose={onClose} title="Conferência e Recepção de Mercadoria" size="xl"
      footer={<><Button variant="outline" onClick={onClose}>Cancelar</Button><Button variant="success" loading={save.isPending} onClick={() => save.mutate()}>Confirmar Recepção</Button></>}>
      <p className="mb-3 text-sm text-muted">Indique as quantidades recebidas. A diferença volta à origem, excepto se marcar «Perdido no transporte» (abatida como quebra).</p>
      <div className="mb-3 grid gap-2 text-sm sm:grid-cols-4">
        <div><span className="text-muted">Nº Guia:</span> <b>{transfer.transferNumber}</b></div>
        <div><span className="text-muted">Origem:</span> <b>{transfer.originWarehouseName}</b></div>
        <div><span className="text-muted">Destino:</span> <b>{transfer.destinationWarehouseName}</b></div>
        <div><span className="text-muted">Transportador:</span> <b>{transfer.driverName ? `${transfer.driverName}${transfer.vehiclePlate ? ` (${transfer.vehiclePlate})` : ''}` : transfer.vehicle ?? '—'}</b></div>
      </div>
      <div className="overflow-x-auto"><table className="min-w-full text-sm">
        <thead className="bg-thead text-xs uppercase text-muted">
          <tr><th className="px-2 py-2 text-left">Produto</th><th className="px-2 text-left">Lote</th><th className="px-2 text-right">Despachado</th><th className="px-2">A Receber</th>
            <th className="px-2 text-right">Divergência</th><th className="px-2">Motivo da Divergência</th><th className="px-2">Perdido</th></tr>
        </thead>
        <tbody className="divide-y divide-hairline">
          {lines.map((l, i) => {
            const diff = (l.quantity ?? 0) - (toNum(rows[i].received) ?? 0);
            return (
              <tr key={l.id ?? i}>
                <td className="px-2 py-1">{l.productName ?? l.productSku ?? `Artigo #${l.productId}`}</td>
                <td className="px-2">{batchNumber(l.batchNumber)}</td>
                <td className="px-2 text-right">{fmtNumber(l.quantity)}</td>
                <td className="px-2"><Input className="w-24 text-right" value={rows[i].received} onChange={(e) => set(i, { received: e.target.value })} /></td>
                <td className={`px-2 text-right ${diff > 0 ? 'text-red-600' : ''}`}>{diff ? fmtNumber(diff) : ''}</td>
                <td className="px-2"><Input value={rows[i].reason} onChange={(e) => set(i, { reason: e.target.value })} /></td>
                <td className="px-2 text-center"><RowCheckbox label="Perdido" checked={rows[i].lost} onChange={(lost) => set(i, { lost })} /></td>
              </tr>
            );
          })}
        </tbody>
      </table></div>
      <div className="mt-3"><Textarea label="Observações da Recepção" value={notes} onChange={(e) => setNotes(e.target.value)} /></div>
    </Modal>
  );
}
