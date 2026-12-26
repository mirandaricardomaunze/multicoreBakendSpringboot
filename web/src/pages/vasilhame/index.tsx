/**
 * Vasilhame — equivalente web de gui/sector/ReturnablesPanel.java (SectorModules.addReturnables).
 * Grades, garrafas, botijas e paletes emprestadas: saldo por cliente, entregas, devoluções e cobrança do que não volta.
 */
import { useMemo, useState } from 'react';
import {
  HiOutlineArchiveBox, HiOutlineArrowPath, HiOutlineArrowRight, HiOutlineArrowUturnLeft, HiOutlineBanknotes, HiOutlineDocumentText,
  HiOutlineExclamationTriangle, HiOutlinePlus, HiOutlinePower, HiOutlineSquares2X2, HiOutlineUsers,
} from 'react-icons/hi2';
import {
  Badge, Button, DataTable, FormGrid, Input, KpiCard, KpiGrid, Modal, PageHeader, Tabs, useTab, type Column,
} from '@/components/ui';
import { useAction, useApi } from '@/hooks/api';
import { useCanChangeRecords } from '@/hooks/useAccess';
import { sectorReturnablesApi } from '@/api/modules/sectorReturnables';
import { companyId, requestKey } from '@/api/modules/sectorLookups';
import { fmtDate, fmtMoney, fmtNumber } from '@/lib/format';
import type {
  ReturnableBalanceDTO, ReturnableItemDTO, ReturnableMovementDTO, ReturnableMovementType,
} from '@/contracts/generated';
import { EntitySelect, datePart, parseNum, sum, useClients, useProducts, useSalesWarehouses } from '@/components/sector/shared';

const KEY = ['sector', 'returnables'];
const TYPE_LABEL: Record<ReturnableMovementType, string> = { OUT: 'ENTREGUE', IN: 'DEVOLVIDO', CHARGED: 'COBRADO' };
const TYPE_TONE: Record<ReturnableMovementType, 'blue' | 'green' | 'red'> = { OUT: 'blue', IN: 'green', CHARGED: 'red' };

export default function VasilhamePage() {
  // A seller only reads balances and movements (SellerWritePolicy): deliveries, returns and charges stay with management.
  const canChange = useCanChangeRecords();
  const [tab, setTab] = useTab('saldos');
  const balances = useApi([...KEY, 'balances'], sectorReturnablesApi.balances);
  const movements = useApi([...KEY, 'movements', 60], () => sectorReturnablesApi.movements(60));
  const items = useApi([...KEY, 'items'], sectorReturnablesApi.items);
  const [selBalance, setSelBalance] = useState<ReturnableBalanceDTO | null>(null);
  const [selItem, setSelItem] = useState<ReturnableItemDTO | null>(null);
  const [movement, setMovement] = useState<{ type: 'OUT' | 'IN'; preset: ReturnableBalanceDTO | null } | null>(null);
  const [charging, setCharging] = useState<ReturnableBalanceDTO | null>(null);
  const [addingItem, setAddingItem] = useState(false);
  const [notice, setNotice] = useState('');

  const all = useMemo(() => balances.data ?? [], [balances.data]);
  const kpis = useMemo(() => ({
    clients: new Set(all.map((b) => b.clientId)).size,
    units: sum(all, (b) => b.balance),
    value: sum(all, (b) => b.value),
    old: all.filter((b) => b.daysOut > 30).length,
  }), [all]);

  const toggle = useAction(
    (i: ReturnableItemDTO) => sectorReturnablesApi.saveItem({ companyId: companyId(), productId: i.productId, active: !i.active }),
    { success: 'Gravado.', invalidate: [KEY], onSuccess: () => setSelItem(null) },
  );

  const refresh = () => { balances.refetch(); movements.refetch(); items.refetch(); };
  const openMovement = (type: 'OUT' | 'IN', preset: ReturnableBalanceDTO | null) => {
    if (!(items.data ?? []).some((i) => i.active)) {
      setNotice('Sem vasilhame definido: marque primeiro os artigos retornáveis no separador Artigos Retornáveis.');
      return;
    }
    setNotice('');
    setMovement({ type, preset });
  };
  const balanceKey = (b: ReturnableBalanceDTO) => `${b.clientId}-${b.itemId}`;

  const balanceCols: Column<ReturnableBalanceDTO>[] = [
    { key: 'clientName', header: 'Cliente' },
    { key: 'itemName', header: 'Vasilhame' },
    { key: 'balance', header: 'Em aberto', align: 'right', render: (b) => fmtNumber(b.balance) },
    { key: 'value', header: 'Valor', align: 'right', render: (b) => fmtMoney(b.value) },
    { key: 'daysOut', header: 'Fora há', align: 'right', render: (b) => <span className={b.daysOut > 30 ? 'font-semibold text-red-600' : ''}>{b.daysOut} {b.daysOut === 1 ? 'dia' : 'dias'}</span> },
    { key: 'lastMovement', header: 'Último movimento', render: (b) => fmtDate(b.lastMovement) },
  ];
  const movementCols: Column<ReturnableMovementDTO>[] = [
    { key: 'createdAt', header: 'Data', value: (m) => m.createdAt ?? '', render: (m) => fmtDate(datePart(m.createdAt)) },
    { key: 'clientName', header: 'Cliente' },
    { key: 'itemName', header: 'Vasilhame' },
    { key: 'type', header: 'Movimento', value: (m) => (m.type ? TYPE_LABEL[m.type] : ''), render: (m) => (m.type ? <Badge tone={TYPE_TONE[m.type]}>{TYPE_LABEL[m.type]}</Badge> : '—') },
    { key: 'quantity', header: 'Quantidade', align: 'right', render: (m) => fmtNumber(m.quantity) },
    { key: 'reference', header: 'Referência', render: (m) => m.reference || '—' },
    { key: 'invoiceNumber', header: 'Fatura', render: (m) => m.invoiceNumber || '—' },
    { key: 'createdBy', header: 'Por' },
  ];
  const itemCols: Column<ReturnableItemDTO>[] = [
    { key: 'productName', header: 'Artigo' },
    { key: 'sku', header: 'Código' },
    { key: 'chargeValue', header: 'Valor a cobrar', align: 'right', render: (i) => fmtMoney(i.chargeValue) },
    { key: 'withClients', header: 'Nos clientes', align: 'right', render: (i) => fmtNumber(i.withClients) },
    { key: 'active', header: 'Estado', render: (i) => <Badge tone={i.active ? 'green' : 'slate'}>{i.active ? 'Activo' : 'Inactivo'}</Badge> },
  ];

  return (
    <>
      <PageHeader title="Vasilhame" subtitle="Grades, garrafas, botijas e paletes emprestadas: saldo por cliente, devoluções e cobrança do que não volta." icon={<HiOutlineArchiveBox />}
        actions={<Button variant="outline" icon={<HiOutlineArrowPath />} onClick={refresh}>Actualizar</Button>} />
      <KpiGrid>
        <KpiCard label="Clientes com vasilhame" value={kpis.clients} hint="Saldos em aberto" tone="blue" icon={<HiOutlineUsers />} />
        <KpiCard label="Unidades fora" value={fmtNumber(kpis.units)} hint="Em todos os clientes" tone="slate" icon={<HiOutlineSquares2X2 />} />
        <KpiCard label="Valor fora" value={fmtMoney(kpis.value)} hint="Ao preço do artigo" tone="amber" icon={<HiOutlineBanknotes />} />
        <KpiCard label="Fora há mais de 30 dias" value={kpis.old} hint="Cobrar ou recolher" tone="red" icon={<HiOutlineExclamationTriangle />} />
      </KpiGrid>
      {notice && <div className="mb-3 rounded-lg border border-blue-200 bg-blue-50 px-3 py-2 text-sm text-blue-700 dark:border-blue-900 dark:bg-blue-950/30 dark:text-blue-300">{notice}</div>}

      <Tabs active={tab} onChange={setTab} tabs={[
        { id: 'saldos', label: 'Saldos por Cliente', icon: <HiOutlineUsers /> },
        { id: 'movimentos', label: 'Movimentos', icon: <HiOutlineArrowPath /> },
        { id: 'artigos', label: 'Artigos Retornáveis', icon: <HiOutlineArchiveBox /> },
      ]} />

      {tab === 'saldos' && (
        <DataTable columns={balanceCols} rows={all} loading={balances.isLoading} searchPlaceholder="Cliente ou vasilhame…"
          rowKey={balanceKey} onRowClick={setSelBalance} selectedKey={selBalance ? balanceKey(selBalance) : null}
          toolbar={canChange && <>
            <Button variant="outline" icon={<HiOutlineDocumentText />} disabled={!selBalance} title="Fatura ao cliente o vasilhame que não vai voltar (só gestão)"
              onClick={() => setCharging(selBalance)}>Cobrar Não Devolvidos</Button>
            <Button icon={<HiOutlineArrowUturnLeft />} onClick={() => openMovement('IN', selBalance)}>Receber Devolução</Button>
            <Button variant="success" icon={<HiOutlineArrowRight />} onClick={() => openMovement('OUT', null)}>Entregar ao Cliente</Button>
          </>} />
      )}
      {tab === 'movimentos' && (
        <DataTable columns={movementCols} rows={movements.data} loading={movements.isLoading} searchPlaceholder="Cliente, vasilhame ou referência…"
          toolbar={<span className="text-xs text-muted">Movimentos (60 dias)</span>} />
      )}
      {tab === 'artigos' && (
        <>
          <p className="mb-2 text-sm text-muted">O preço de venda do artigo é o valor cobrado quando o vasilhame não volta.</p>
          <DataTable columns={itemCols} rows={items.data} loading={items.isLoading} onRowClick={setSelItem} selectedKey={selItem?.id ?? null}
            toolbar={canChange && <>
              <Button variant="outline" icon={<HiOutlinePower />} disabled={!selItem} loading={toggle.isPending}
                onClick={() => selItem && toggle.mutate(selItem)}>Activar / Desactivar</Button>
              <Button variant="success" icon={<HiOutlinePlus />} onClick={() => setAddingItem(true)}>Marcar Artigo como Vasilhame</Button>
            </>} />
        </>
      )}

      {movement && <MovementModal type={movement.type} preset={movement.preset} items={(items.data ?? []).filter((i) => i.active)} onClose={() => setMovement(null)} />}
      {charging && <ChargeModal b={charging} onClose={() => setCharging(null)} />}
      {addingItem && <ItemModal existing={items.data ?? []} onClose={() => setAddingItem(false)} />}
    </>
  );
}

function MovementModal({ type, preset, items, onClose }: { type: 'OUT' | 'IN'; preset: ReturnableBalanceDTO | null; items: ReturnableItemDTO[]; onClose: () => void }) {
  const out = type === 'OUT';
  const clients = useClients();
  const warehouses = useSalesWarehouses();
  const [clientId, setClientId] = useState<number | null>(preset?.clientId ?? null);
  const [itemId, setItemId] = useState<number | null>(preset?.itemId ?? items[0]?.id ?? null);
  const [warehouseId, setWarehouseId] = useState<number | null>(null);
  const [qty, setQty] = useState(preset && !out ? String(preset.balance ?? '') : '');
  const [reference, setReference] = useState('');
  const [error, setError] = useState('');
  const [key] = useState(() => `RT-${requestKey()}`);
  const whs = warehouses.data ?? [];
  const wh = warehouseId ?? whs[0]?.id ?? null;

  const record = useAction(sectorReturnablesApi.record, {
    success: (r) => `${fmtNumber(r.quantity)} ${r.itemName ?? ''}${out ? ' — entrega a ' : ' — devolução de '}${r.clientName ?? ''}.`,
    invalidate: [KEY], onSuccess: onClose,
  });
  const submit = () => {
    setError('');
    if (!clientId) return setError('Escolha o cliente.');
    if (!wh) return setError('Crie um armazém de vendas primeiro.');
    const q = parseNum(qty);
    if (q == null || q <= 0) return setError('Indique a quantidade.');
    record.mutate({ companyId: companyId(), clientId, itemId, warehouseId: wh, type, quantity: q, reference: reference.trim(), notes: null, requestKey: key });
  };

  return (
    <Modal open onClose={onClose} title={out ? 'Entregar Vasilhame' : 'Receber Devolução'}
      footer={<><Button variant="outline" onClick={onClose}>Cancelar</Button><Button loading={record.isPending} onClick={submit}>{out ? 'Entregar' : 'Receber'}</Button></>}>
      <p className="mb-3 text-sm text-muted">{out ? 'Fica em nome do cliente.' : 'Volta ao armazém da loja.'}</p>
      <FormGrid>
        <EntitySelect label="Cliente" required placeholder="Escolha o cliente…" items={(clients.data ?? []).filter((c) => c.taxId !== '000000000')}
          getId={(c) => c.id} getLabel={(c) => `${c.name ?? ''}${c.taxId ? `  ·  NUIT ${c.taxId}` : ''}`} value={clientId} onChange={setClientId} />
        <EntitySelect label="Vasilhame" items={items} getId={(i) => i.id} getLabel={(i) => i.productName ?? ''} value={itemId} onChange={setItemId} />
        <EntitySelect label={out ? 'Sai do armazém' : 'Volta para o armazém'} items={whs} getId={(w) => w.id} getLabel={(w) => w.name ?? ''} value={wh} onChange={setWarehouseId} />
        <Input label="Quantidade" required inputMode="decimal" value={qty} onChange={(e) => setQty(e.target.value)} />
        <Input label="Referência (fatura, guia)" value={reference} onChange={(e) => setReference(e.target.value)} containerClassName="field-full" />
      </FormGrid>
      {error && <p className="mt-2 text-sm text-red-600">{error}</p>}
    </Modal>
  );
}

function ChargeModal({ b, onClose }: { b: ReturnableBalanceDTO; onClose: () => void }) {
  const [qty, setQty] = useState(String(b.balance ?? ''));
  const [notes, setNotes] = useState('');
  const [error, setError] = useState('');
  const [key] = useState(() => `RTC-${requestKey()}`);
  const charge = useAction(sectorReturnablesApi.charge, {
    success: (r) => `Fatura ${r.invoiceNumber ?? ''} emitida a ${b.clientName ?? ''}.`, invalidate: [KEY], onSuccess: onClose,
  });
  const submit = () => {
    const q = parseNum(qty);
    if (q == null || q <= 0) return setError('Indique a quantidade.');
    charge.mutate({ companyId: companyId(), clientId: b.clientId, itemId: b.itemId, quantity: q, notes: notes.trim(), requestKey: key });
  };
  return (
    <Modal open onClose={onClose} title="Cobrar Vasilhame Não Devolvido" size="sm"
      footer={<><Button variant="outline" onClick={onClose}>Cancelar</Button><Button icon={<HiOutlineDocumentText />} loading={charge.isPending} onClick={submit}>Emitir Fatura</Button></>}>
      <div className="form-flow">
        <p className="text-sm">{b.clientName} tem {fmtNumber(b.balance)} {b.itemName} em aberto há {b.daysOut} dias. É emitida uma fatura ao preço do artigo e essa quantidade deixa de contar no saldo.</p>
        <Input label="Quantidade a cobrar" required inputMode="decimal" hint={`No máximo ${fmtNumber(b.balance)}`} error={error || undefined}
          value={qty} onChange={(e) => setQty(e.target.value)} />
        <Input label="Motivo" value={notes} onChange={(e) => setNotes(e.target.value)} />
      </div>
    </Modal>
  );
}

function ItemModal({ existing, onClose }: { existing: ReturnableItemDTO[]; onClose: () => void }) {
  const products = useProducts();
  const [productId, setProductId] = useState<number | null>(null);
  const [error, setError] = useState('');
  const tracked = (products.data ?? []).filter((p) => p.stockTracked && !existing.some((i) => i.productId === p.id));
  const save = useAction(
    (id: number) => sectorReturnablesApi.saveItem({ companyId: companyId(), productId: id, active: true }),
    { success: (r) => `${r.productName ?? ''} passa a ser tratado como vasilhame.`, invalidate: [KEY], onSuccess: onClose },
  );
  return (
    <Modal open onClose={onClose} title="Marcar como Vasilhame" size="sm"
      footer={<><Button variant="outline" onClick={onClose}>Cancelar</Button>
        <Button loading={save.isPending} onClick={() => (productId ? save.mutate(productId) : setError('Escolha o artigo.'))}>Guardar</Button></>}>
      <p className="mb-3 text-sm text-muted">Artigo emprestado ao cliente e devolvido.</p>
      <EntitySelect label="Artigo" required hint="Tem de controlar stock" error={error || undefined} placeholder="Pesquisar grade, garrafa, botija ou palete"
        items={tracked} getId={(p) => p.id} getLabel={(p) => `${p.sku ?? ''} · ${p.name ?? ''}`} value={productId} onChange={setProductId} />
    </Modal>
  );
}
