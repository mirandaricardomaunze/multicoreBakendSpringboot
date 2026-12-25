/** Inventário Físico — gui/inventory/PhysicalInventoryPanel + OperationsCoordinator + CloseSummary + CountSheetAction. */
import { useEffect, useState } from 'react';
import toast from 'react-hot-toast';
import { HiOutlineArrowDown, HiOutlineArrowUp, HiOutlineCube, HiOutlineListBullet, HiOutlinePlay, HiOutlinePlus, HiOutlinePrinter, HiOutlineCheck, HiOutlineNoSymbol } from 'react-icons/hi2';
import { Badge, Button, ConfirmDialog, DataTable, Input, KpiCard, KpiGrid, Modal, QueryState, Select, StatusBadge, type Column, ActionMenu } from '@/components/ui';
import { useAction, useApi } from '@/hooks/api';
import { errorText, openBlob } from '@/api/http';
import { inventoryCountingApi } from '@/api/modules/inventoryCounting';
import { inventoryApi } from '@/api/modules/inventory';
import type { InventoryItemDTO, InventorySessionDTO } from '@/contracts/generated';
import { fmtDateTime, fmtMoney, fmtNumber, today } from '@/lib/format';
import { WarehouseSelect, toNum, useCompanyId, useWarehouses } from './components';

const signed = (n?: number | null) => `${(n ?? 0) > 0 ? '+' : ''}${fmtMoney(n ?? 0)}`;

export default function PhysicalInventoryTab() {
  const companyId = useCompanyId();
  const sessions = useApi(['inventory', 'counting', 'sessions'], inventoryCountingApi.listSessions);
  const [sessionId, setSessionId] = useState<number | null>(null);
  const current = useApi(['inventory', 'counting', 'session', sessionId], () => inventoryCountingApi.getSessionById(sessionId!), { enabled: sessionId != null });
  const [creating, setCreating] = useState(false);
  const [sheet, setSheet] = useState(false);
  const [closing, setClosing] = useState(false);
  const [cancelling, setCancelling] = useState(false);
  const [code, setCode] = useState('');
  const [qty, setQty] = useState('1');
  const [editing, setEditing] = useState<InventoryItemDTO | null>(null);

  useEffect(() => {
    if (sessionId == null && sessions.data?.length) {
      const open = sessions.data.find((s) => s.status === 'IN_PROGRESS' || s.status === 'DRAFT') ?? sessions.data[0];
      setSessionId(open.id ?? null);
    }
  }, [sessions.data, sessionId]);

  const s = current.data;
  const start = useAction(() => inventoryCountingApi.startCounting(sessionId!), { success: 'Contagem de inventário iniciada.', invalidate: [['inventory', 'counting']] });
  const cancel = useAction(() => inventoryCountingApi.cancelSession(sessionId!), { success: 'Sessão cancelada.', invalidate: [['inventory', 'counting']], onSuccess: () => setCancelling(false) });
  const scan = useAction(() => {
    if (!code.trim()) throw new Error('Indique ou bipe o código do produto antes de registar a contagem.');
    const q = toNum(qty);
    if (q == null || q < 0) throw new Error('Quantidade inválida.');
    // The server matches the barcode only; an SKU (the field accepts both) is resolved to the session item here.
    const typed = code.trim();
    const bySku = (s?.items ?? []).find((i) => i.productCode?.toLowerCase() === typed.toLowerCase() && i.barcode !== typed);
    return inventoryCountingApi.recordCount(sessionId!, { itemId: bySku?.id ?? null, countedQuantity: q, barcode: bySku ? null : typed, incrementMode: true, notes: null });
  }, { invalidate: [['inventory', 'counting', 'session']], onSuccess: () => { setCode(''); setQty('1'); } });

  const columns: Column<InventoryItemDTO>[] = [
    { key: 'productCode', header: 'Código' }, { key: 'productName', header: 'Produto' },
    { key: 'expectedQuantity', header: 'Esperado', align: 'right', render: (i) => (s?.blindCounting ? '•••' : fmtNumber(i.expectedQuantity)) },
    { key: 'countedQuantity', header: 'Contado', align: 'right', render: (i) => (i.counted ? fmtNumber(i.countedQuantity) : <span className="text-muted">—</span>) },
    { key: 'difference', header: 'Diferença', align: 'right', render: (i) => (i.counted ? <span className={(i.difference ?? 0) < 0 ? 'text-red-600' : (i.difference ?? 0) > 0 ? 'text-emerald-600' : ''}>{fmtNumber(i.difference)}</span> : '—') },
    { key: 'unitCost', header: 'Custo Unit. (MT)', wideOnly: true, align: 'right', render: (i) => fmtMoney(i.unitCost) },
    { key: 'financialImpact', header: 'Impacto (MT)', align: 'right', render: (i) => (i.counted ? signed(i.financialImpact) : '—') },
    { key: 'notes', header: 'Notas', wideOnly: true },
    { key: 'a', header: '', sortable: false, render: (i) => s?.status === 'IN_PROGRESS' && <Button size="xs" variant="outline" onClick={() => setEditing(i)}>Contar</Button> },
  ];

  return (
    <>
      <div className="mb-4 flex flex-wrap items-end gap-2">
        <Select label="Sessão de inventário" value={sessionId ?? ''} onChange={(e) => setSessionId(Number(e.target.value))} containerClassName="min-w-0 sm:min-w-[280px]"
          options={(sessions.data ?? []).map((x) => ({ value: x.id!, label: `${x.inventoryNumber} · ${x.warehouseName ?? '—'} · ${x.description ?? ''}` }))} placeholder="— Seleccione —" />
        <Button variant="success" icon={<HiOutlinePlus />} onClick={() => setCreating(true)}>Nova Sessão</Button>
        <ActionMenu label="Acções da sessão">
          {s?.status === 'DRAFT' && <Button icon={<HiOutlinePlay />} loading={start.isPending} onClick={() => start.mutate()}>Iniciar Contagem</Button>}
          {s?.status === 'IN_PROGRESS' && <Button variant="success" icon={<HiOutlineCheck />} onClick={() => setClosing(true)}>Fechar e Acertar</Button>}
          {(s?.status === 'DRAFT' || s?.status === 'IN_PROGRESS') && <Button variant="outline" icon={<HiOutlineNoSymbol />} onClick={() => setCancelling(true)}>Cancelar Sessão</Button>}
          <Button variant="outline" icon={<HiOutlineListBullet />} onClick={() => setSheet(true)}>Folha de Contagem</Button>
          {s && <Button variant="outline" icon={<HiOutlinePrinter />} onClick={() => openBlob(inventoryCountingApi.renderPdf(s.id!)).catch((e) => toast.error(errorText(e)))}>Dossiê PDF</Button>}
        </ActionMenu>
      </div>

      {s && (
        <>
          <div className="mb-3 flex flex-wrap items-center gap-2 text-sm">
            <b>{s.inventoryNumber}</b><StatusBadge status={s.status} /><span className="text-muted">{s.warehouseName} · início {fmtDateTime(s.startDate)}{s.endDate ? ` · fim ${fmtDateTime(s.endDate)}` : ''}</span>
            {s.blindCounting && <Badge tone="blue">Contagem cega</Badge>}
          </div>
          <KpiGrid>
            <KpiCard label="Total de Produtos" value={s.totalItems} hint="Itens no inventário" tone="blue" icon={<HiOutlineCube />} />
            <KpiCard label="Produtos Contados" value={s.itemsCounted} hint="Itens bipados/registados" tone="green" icon={<HiOutlineCheck />} />
            <KpiCard label="Sobras (MT)" value={fmtMoney(s.totalSurplusValue ?? 0)} hint="Impacto positivo de stock" tone="blue" icon={<HiOutlineArrowUp />} />
            <KpiCard label="Faltas (MT)" value={fmtMoney(s.totalDeficitValue ?? 0)} hint="Impacto negativo de stock" tone="red" icon={<HiOutlineArrowDown />} />
          </KpiGrid>
          {s.status === 'IN_PROGRESS' && (
            <form className="mb-3 flex flex-wrap items-end gap-2" onSubmit={(e) => { e.preventDefault(); scan.mutate(); }}>
              <Input label="Código de Barras / SKU" autoFocus value={code} onChange={(e) => setCode(e.target.value)} placeholder="Bipar ou introduzir (Enter para adicionar)" containerClassName="min-w-0 sm:min-w-[280px]" />
              <Input label="Quantidade" className="w-24" value={qty} onChange={(e) => setQty(e.target.value)} />
              <Button type="submit" variant="success" loading={scan.isPending}>Registar</Button>
            </form>
          )}
        </>
      )}
      {sessionId == null ? <p className="py-8 text-center text-sm text-muted">Abra ou seleccione uma sessão de inventário.</p>
        : <DataTable columns={columns} rows={s?.items ?? []} loading={current.isLoading} searchPlaceholder="Pesquisar na contagem…" />}

      {creating && <CreateSessionModal onClose={() => setCreating(false)} onCreated={(x) => setSessionId(x.id ?? null)} />}
      {sheet && <CountSheetModal companyId={companyId} onClose={() => setSheet(false)} />}
      {closing && s && <ClosePreviewModal session={s} onClose={() => setClosing(false)} />}
      {editing && s && <CountItemModal session={s} item={editing} onClose={() => setEditing(null)} />}
      <ConfirmDialog open={cancelling} onClose={() => setCancelling(false)} title="Cancelar Inventário" confirmLabel="Cancelar Sessão" loading={cancel.isPending}
        message={`Deseja cancelar a sessão ${s?.inventoryNumber}?`} onConfirm={() => cancel.mutate()} />
    </>
  );
}

function CreateSessionModal({ onClose, onCreated }: { onClose: () => void; onCreated: (s: InventorySessionDTO) => void }) {
  const warehouses = useWarehouses();
  const [wid, setWid] = useState<number | null>(null);
  const [desc, setDesc] = useState(`Inventário Físico ${today()}`);
  const save = useAction(() => {
    const w = wid ?? warehouses.data?.[0]?.id;
    if (!w) throw new Error('Não há armazéns activos para inventariar.');
    return inventoryCountingApi.createSession({ description: desc.trim(), blindCounting: false, categoryFilter: null, warehouseId: w });
  }, { success: (s) => `Sessão ${s.inventoryNumber} aberta.`, invalidate: [['inventory', 'counting']], onSuccess: (s) => { onCreated(s); onClose(); } });
  return (
    <Modal open onClose={onClose} title="Abertura de Nova Sessão de Inventário" size="sm"
      footer={<><Button variant="outline" onClick={onClose}>Cancelar</Button><Button loading={save.isPending} onClick={() => save.mutate()}>Abrir Sessão</Button></>}>
      <p className="mb-3 text-sm text-muted">Escolha o armazém: o esperado e os acertos são só desse armazém.</p>
      <div className="form-flow">
        <WarehouseSelect warehouses={warehouses.data ?? []} value={wid ?? warehouses.data?.[0]?.id ?? null} onChange={setWid} label="Armazém a inventariar" />
        <Input label="Descrição" value={desc} onChange={(e) => setDesc(e.target.value)} />
      </div>
    </Modal>
  );
}

function CountSheetModal({ companyId, onClose }: { companyId: number; onClose: () => void }) {
  const warehouses = useWarehouses();
  const [wid, setWid] = useState<number | null>(null);
  const [busy, setBusy] = useState(false);
  const go = async () => {
    setBusy(true);
    try { await openBlob(inventoryApi.renderCountSheet(companyId, wid)); onClose(); } catch (e) { toast.error(errorText(e)); } finally { setBusy(false); }
  };
  return (
    <Modal open onClose={onClose} title="Folha de Contagem" size="sm"
      footer={<><Button variant="outline" onClick={onClose}>Cancelar</Button><Button loading={busy} icon={<HiOutlinePrinter />} onClick={go}>Gerar Folha</Button></>}>
      <p className="mb-3 text-sm text-muted">Lista para contar à mão, sem as quantidades do sistema.</p>
      <WarehouseSelect warehouses={warehouses.data ?? []} value={wid} onChange={setWid} label="Armazém a contar" placeholder="Todos os armazéns" />
    </Modal>
  );
}

function CountItemModal({ session, item, onClose }: { session: InventorySessionDTO; item: InventoryItemDTO; onClose: () => void }) {
  const [v, setV] = useState(item.counted ? String(item.countedQuantity ?? '') : '');
  const save = useAction(() => {
    if (!v.trim()) throw new Error('Indique a quantidade contada.');
    const n = toNum(v);
    if (n == null) throw new Error(`Quantidade inválida: "${v.trim()}"`);
    if (n < 0) throw new Error('A quantidade contada não pode ser negativa.');
    return inventoryCountingApi.recordCount(session.id!, { itemId: item.id, countedQuantity: n, barcode: null, incrementMode: false, notes: null });
  }, { invalidate: [['inventory', 'counting', 'session']], onSuccess: onClose });
  return (
    <Modal open onClose={onClose} title={`Contagem — ${item.productName}`} size="sm"
      footer={<><Button variant="outline" onClick={onClose}>Cancelar</Button><Button loading={save.isPending} onClick={() => save.mutate()}>Guardar</Button></>}>
      <Input label="Quantidade contada" autoFocus inputMode="decimal" value={v} onChange={(e) => setV(e.target.value)} />
    </Modal>
  );
}

function ClosePreviewModal({ session, onClose }: { session: InventorySessionDTO; onClose: () => void }) {
  // Off once the close starts: the ['inventory'] invalidation must not ask a preview of a session that is already closed (400).
  const [closing, setClosing] = useState(false);
  const q = useApi(['inventory', 'counting', 'close-preview', session.id], () => inventoryCountingApi.closePreview(session.id!), { enabled: !closing });
  const close = useAction(async () => {
    setClosing(true);
    try { return await inventoryCountingApi.closeAndAdjustStock(session.id!); } catch (e) { setClosing(false); throw e; }
  }, {
    success: () => `Inventário fechado: ${q.data?.adjustLines ?? 0} artigo(s) acertado(s).`, invalidate: [['inventory'], ['stock']], onSuccess: onClose,
  });
  return (
    <Modal open onClose={onClose} title={`Fecho e Acerto — ${session.inventoryNumber}`} size="lg"
      footer={<><Button variant="outline" onClick={onClose}>Cancelar</Button><Button variant="success" disabled={!q.data} loading={close.isPending} onClick={() => close.mutate()}>Fechar e Acertar</Button></>}>
      <QueryState query={q}>{(p) => (
        <>
          <ul className="mb-3 grid gap-1 text-sm sm:grid-cols-2">
            <li>Armazém: <b>{p.warehouseName}</b></li><li>Artigos contados: <b>{p.countedLines}</b></li>
            <li>Artigos a acertar: <b>{p.adjustLines}</b></li><li>Artigos não contados: <b>{p.uncountedLines}</b> (não serão alterados)</li>
            <li>Sobras: <b>{fmtMoney(p.surplusValue)}</b></li><li>Faltas: <b>{fmtMoney(p.deficitValue)}</b></li>
            <li>Variação líquida: <b>{signed(p.netValue)}</b></li>
          </ul>
          <DataTable search={false} dense rows={p.lines ?? []} rowKey={(l) => l.productId ?? 0} columns={[
            { key: 'productCode', header: 'Código' }, { key: 'productName', header: 'Produto' },
            { key: 'expectedQuantity', header: 'Esperado', align: 'right', render: (l) => fmtNumber(l.expectedQuantity) },
            { key: 'countedQuantity', header: 'Contado', align: 'right', render: (l) => fmtNumber(l.countedQuantity) },
            { key: 'difference', header: 'Diferença', align: 'right', render: (l) => fmtNumber(l.difference) },
            { key: 'financialImpact', header: 'Impacto (MT)', align: 'right', render: (l) => signed(l.financialImpact) },
          ]} />
        </>
      )}</QueryState>
    </Modal>
  );
}
