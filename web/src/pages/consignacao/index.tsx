/**
 * Consignação e Rota — equivalente web de gui/sector/ConsignmentPanel.java (SectorModules.addConsignment).
 * De manhã a viatura deixa mercadoria no revendedor (guia CG); no acerto conta-se o que voltou bom e estragado
 * e fatura-se ao revendedor só o vendido, ao preço da sua tabela.
 */
import { useMemo, useState } from 'react';
import {
  HiOutlineTruck, HiOutlineArrowPath, HiOutlineScale, HiOutlinePlus, HiOutlineTrash, HiOutlineDocumentText, HiOutlineArrowUturnLeft,
  HiOutlineClipboardDocumentList,
} from 'react-icons/hi2';
import {
  Badge, Button, Card, DataTable, EmptyState, FormGrid, Input, KpiCard, KpiGrid, Modal, PageHeader, Select, type Column, useRevealDetail,
} from '@/components/ui';
import { useAction, useApi } from '@/hooks/api';
import { useCanChangeRecords } from '@/hooks/useAccess';
import { sectorConsignmentApi } from '@/api/modules/sectorConsignment';
import { requestKey, sectorLookups } from '@/api/modules/sectorLookups';
import { companyId } from '@/api/modules/sectorLookups';
import { openBlob } from '@/api/http';
import { fmtDate, fmtMoney, fmtNumber, today } from '@/lib/format';
import type { ConsignmentDTO } from '@/contracts/generated';
import { EntitySelect, parseNum, sum, useClients, useProducts, useSalesWarehouses } from '@/components/sector/shared';
import { warnAlreadyListed } from '@/components/domain/lines';

const OPEN = 'No revendedor';
const SETTLED = 'Acertada';
const KEY = ['sector', 'consignments'];

/** ConsignmentPanel.sum(d, delivered) */
const total = (d: ConsignmentDTO, delivered: boolean) => sum(d.lines, (l) => (delivered ? l.delivered : l.sold));

export default function ConsignacaoPage() {
  // A seller only reads consignments (SellerWritePolicy): delivering and settling stay with management.
  const canChange = useCanChangeRecords();
  const list = useApi([...KEY, 30], () => sectorConsignmentApi.list(30));
  const [state, setState] = useState<string>(OPEN);
  const [selectedId, setSelectedId] = useState<number | null>(null);
  const detailGrid = useRevealDetail(selectedId);
  const [delivering, setDelivering] = useState(false);
  const [settling, setSettling] = useState<ConsignmentDTO | null>(null);

  const all = useMemo(() => list.data ?? [], [list.data]);
  const rows = useMemo(() => all.filter((d) => !state || (d.status === 'SETTLED' ? SETTLED : OPEN) === state), [all, state]);
  const selected = all.find((d) => d.id === selectedId) ?? null;

  const kpis = useMemo(() => {
    const t = today();
    const settled = all.filter((d) => d.status === 'SETTLED');
    const delivered = settled.reduce((a, d) => a + total(d, true), 0);
    const sold = settled.reduce((a, d) => a + total(d, false), 0);
    return {
      open: all.length - settled.length,
      deliveredToday: all.filter((d) => d.deliveryDate === t).reduce((a, d) => a + total(d, true), 0),
      invoiced: sum(settled, (d) => d.invoiceTotal),
      leftovers: delivered === 0 ? '—' : `${(((delivered - sold) * 100) / delivered).toFixed(1).replace('.', ',')}%`,
    };
  }, [all]);

  const columns: Column<ConsignmentDTO>[] = [
    { key: 'deliveryDate', header: 'Data', render: (d) => fmtDate(d.deliveryDate) },
    { key: 'number', header: 'Guia' },
    { key: 'clientName', header: 'Revendedor' },
    { key: 'route', header: 'Rota', render: (d) => d.route || '—' },
    { key: 'lines', header: 'Artigos', align: 'right', value: (d) => d.lines?.length ?? 0, render: (d) => d.lines?.length ?? 0 },
    { key: 'delivered', header: 'Entregue', align: 'right', value: (d) => total(d, true), render: (d) => fmtNumber(total(d, true)) },
    { key: 'sold', header: 'Vendido', align: 'right', value: (d) => (d.status === 'SETTLED' ? total(d, false) : null),
      render: (d) => (d.status === 'SETTLED' ? fmtNumber(total(d, false)) : '—') },
    { key: 'status', header: 'Estado', value: (d) => (d.status === 'SETTLED' ? SETTLED : OPEN),
      render: (d) => <Badge tone={d.status === 'SETTLED' ? 'green' : 'amber'}>{d.status === 'SETTLED' ? SETTLED : OPEN}</Badge> },
    { key: 'invoiceNumber', header: 'Fatura', render: (d) => d.invoiceNumber || '—' },
    { key: 'invoiceTotal', header: 'Faturado', align: 'right', render: (d) => fmtMoney(d.invoiceTotal) },
  ];

  return (
    <>
      <PageHeader title="Consignação e Rota" subtitle="Pão e bebidas deixados nos revendedores: guia de entrega, recolha das sobras e fatura só do vendido." icon={<HiOutlineTruck />}
        actions={<>
          <Button variant="outline" icon={<HiOutlineArrowPath />} onClick={() => list.refetch()}>Actualizar</Button>
          {canChange && <Button variant="primary" icon={<HiOutlineScale />} disabled={!selected || selected.status !== 'OPEN'}
            title="Conta o que voltou e fatura ao revendedor só o vendido (gestão)" onClick={() => setSettling(selected)}>Acertar</Button>}
          {canChange && <Button variant="success" icon={<HiOutlineTruck />} onClick={() => setDelivering(true)}>Nova Entrega</Button>}
        </>} />
      <KpiGrid>
        <KpiCard label="No revendedor" value={kpis.open} hint="Guias por acertar" tone="amber" icon={<HiOutlineTruck />} />
        <KpiCard label="Entregue hoje" value={fmtNumber(kpis.deliveredToday)} hint="Unidades na rota" tone="blue" icon={<HiOutlineClipboardDocumentList />} />
        <KpiCard label="Faturado (30 dias)" value={fmtMoney(kpis.invoiced)} hint="Só o vendido" tone="green" icon={<HiOutlineDocumentText />} />
        <KpiCard label="Sobras" value={kpis.leftovers} hint="Devolvido nas guias acertadas" tone="slate" icon={<HiOutlineArrowUturnLeft />} />
      </KpiGrid>

      <div ref={detailGrid} className="grid gap-4 xl:grid-cols-[minmax(0,1.6fr)_minmax(0,1fr)]">
        <DataTable columns={columns} rows={rows} loading={list.isLoading} searchPlaceholder="Revendedor, rota ou guia…"
          onRowClick={(d) => setSelectedId(d.id ?? null)} selectedKey={selectedId}
          toolbar={<Select value={state} onChange={(e) => setState(e.target.value)} className="w-44"
            options={[{ value: '', label: 'Todos os estados' }, { value: OPEN, label: OPEN }, { value: SETTLED, label: SETTLED }]} />} />
        <Detail d={selected} />
      </div>

      {delivering && <DeliveryModal onClose={() => setDelivering(false)} onDone={(d) => setSelectedId(d.id ?? null)} />}
      {settling && <SettleModal d={settling} onClose={() => setSettling(null)} />}
    </>
  );
}

function Detail({ d }: { d: ConsignmentDTO | null }) {
  if (!d) {
    return (
      <Card>
        <EmptyState title="Entregue, devolvido e vendido"
          description="Escolha uma guia para ver cada artigo. Só o vendido é faturado ao revendedor." />
      </Card>
    );
  }
  const settled = d.status === 'SETTLED';
  return (
    <Card title={`${d.number ?? ''} · ${d.clientName ?? ''}`}
      actions={settled && d.invoiceId ? (
        <Button size="sm" variant="outline" icon={<HiOutlineDocumentText />}
          onClick={() => openBlob(sectorLookups.renderInvoice(d.invoiceId!)).catch(() => undefined)}>Fatura</Button>
      ) : undefined}>
      <div className="overflow-x-auto">
        <table className="min-w-full text-sm">
          <thead className="text-xs uppercase text-muted">
            <tr><th className="py-1 text-left">Artigo</th><th className="text-right">Entregue</th><th className="text-right">Voltou bom</th>
              <th className="text-right">Estragado</th><th className="text-right">Vendido</th></tr>
          </thead>
          <tbody className="divide-y divide-hairline">
            {(d.lines ?? []).map((l) => (
              <tr key={l.id}>
                <td className="py-1.5">{l.productName}</td>
                <td className="text-right">{fmtNumber(l.delivered)}</td>
                <td className="text-right">{settled ? fmtNumber(l.returned) : '—'}</td>
                <td className="text-right">{settled ? fmtNumber(l.damaged) : '—'}</td>
                <td className="text-right">{settled ? fmtNumber(l.sold) : 'por acertar'}</td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
      <p className={`mt-3 text-sm font-semibold ${settled ? 'text-emerald-600' : 'text-amber-600'}`}>
        {settled
          ? `Faturado ${fmtMoney(d.invoiceTotal)}${d.invoiceNumber ? `  ·  ${d.invoiceNumber}` : ''}  ·  acertado por ${d.settledBy ?? '—'}`
          : `Mercadoria no revendedor desde ${fmtDate(d.deliveryDate)}  ·  saiu de ${d.sourceWarehouseName ?? '—'}`}
      </p>
    </Card>
  );
}

function DeliveryModal({ onClose, onDone }: { onClose: () => void; onDone: (d: ConsignmentDTO) => void }) {
  const clients = useClients();
  const products = useProducts();
  const warehouses = useSalesWarehouses();
  const [clientId, setClientId] = useState<number | null>(null);
  const [warehouseId, setWarehouseId] = useState<number | null>(null);
  const [date, setDate] = useState(today());
  const [route, setRoute] = useState('');
  const [pick, setPick] = useState<number | null>(null);
  const [lines, setLines] = useState<Array<{ productId: number; name: string; qty: string }>>([]);
  const [error, setError] = useState('');
  const [key] = useState(() => `CG-${requestKey()}`);

  const resellers = (clients.data ?? []).filter((c) => c.taxId !== '000000000');
  const whs = warehouses.data ?? [];
  const wh = warehouseId ?? whs[0]?.id ?? null;

  const deliver = useAction(sectorConsignmentApi.deliver, {
    success: (r) => `Guia ${r.number} entregue a ${r.clientName}.`, invalidate: [KEY],
    onSuccess: (r) => { onDone(r); onClose(); },
  });

  const add = () => {
    const p = products.data?.find((x) => x.id === pick);
    if (!p) return;
    if (lines.some((l) => l.productId === p.id)) { warnAlreadyListed(p.name); setPick(null); return; }
    setLines([...lines, { productId: p.id!, name: p.name ?? '', qty: '' }]);
    setPick(null);
  };

  const submit = () => {
    setError('');
    if (!clientId) return setError('Escolha o revendedor.');
    if (!wh) return setError('Crie um armazém de vendas antes de entregar em consignação.');
    const req = lines.map((l) => ({ productId: l.productId, quantity: parseNum(l.qty) ?? 0 })).filter((l) => l.quantity > 0);
    if (!req.length) return setError('Indique a quantidade de pelo menos um artigo.');
    deliver.mutate({ companyId: companyId(), clientId, warehouseId: wh, deliveryDate: date || today(), route: route.trim(), lines: req, requestKey: key });
  };

  return (
    <Modal open onClose={onClose} title="Nova Entrega em Consignação" size="lg"
      footer={<><Button variant="outline" onClick={onClose}>Cancelar</Button><Button loading={deliver.isPending} onClick={submit}>Entregar</Button></>}>
      <div className="space-y-3">
        <p className="text-sm text-muted">Mercadoria deixada no revendedor.</p>
        <FormGrid>
          <EntitySelect label="Revendedor" required hint="Paga ao preço da sua tabela de preços" placeholder="Escolha o revendedor…"
            items={resellers} getId={(c) => c.id} getLabel={(c) => `${c.name ?? ''}${c.taxId ? `  ·  NUIT ${c.taxId}` : ''}`}
            value={clientId} onChange={setClientId} />
          <EntitySelect label="Sai do armazém" items={whs} getId={(w) => w.id} getLabel={(w) => w.name ?? ''} value={wh} onChange={setWarehouseId} />
          <Input label="Dia" type="date" value={date} onChange={(e) => setDate(e.target.value)} />
          <Input label="Rota / viatura" value={route} onChange={(e) => setRoute(e.target.value)} />
        </FormGrid>
        <div className="flex items-end gap-2">
          <EntitySelect containerClassName="flex-1" label="Artigos entregues" placeholder="Acrescentar artigo à guia…"
            items={products.data} getId={(p) => p.id} getLabel={(p) => `${p.sku ?? ''} · ${p.name ?? ''}`} value={pick} onChange={setPick} />
          <Button variant="secondary" icon={<HiOutlinePlus />} onClick={add}>Acrescentar</Button>
        </div>
        {lines.length > 0 && (
          <div className="overflow-x-auto"><table className="min-w-full text-sm">
            <thead className="text-xs uppercase text-muted"><tr><th className="text-left">Artigo</th><th className="w-40 text-left">Quantidade</th><th /></tr></thead>
            <tbody>
              {lines.map((l, i) => (
                <tr key={l.productId}>
                  <td className="py-1">{l.name}</td>
                  <td><Input inputMode="decimal" value={l.qty} onChange={(e) => setLines(lines.map((x, j) => (j === i ? { ...x, qty: e.target.value } : x)))} /></td>
                  <td className="text-right"><Button size="xs" variant="ghost" icon={<HiOutlineTrash />} onClick={() => setLines(lines.filter((_, j) => j !== i))} /></td>
                </tr>
              ))}
            </tbody>
          </table></div>
        )}
        {error && <p className="text-sm text-red-600">{error}</p>}
      </div>
    </Modal>
  );
}

function SettleModal({ d, onClose }: { d: ConsignmentDTO; onClose: () => void }) {
  const lines = d.lines ?? [];
  const [values, setValues] = useState(() => lines.map(() => ({ returned: '0', damaged: '0' })));
  const settle = useAction(
    () => sectorConsignmentApi.settle(d.id!, {
      companyId: companyId(),
      lines: lines.map((l, i) => ({ lineId: l.id, returned: parseNum(values[i].returned) ?? 0, damaged: parseNum(values[i].damaged) ?? 0 })),
    }),
    {
      success: (r) => (r.invoiceNumber == null
        ? `Guia ${d.number} de ${d.clientName} acertada sem nada vendido.`
        : `Guia ${d.number} acertada com a fatura ${r.invoiceNumber} de ${fmtMoney(r.invoiceTotal)}.`),
      invalidate: [KEY], onSuccess: onClose,
    },
  );
  const set = (i: number, k: 'returned' | 'damaged', v: string) => setValues(values.map((x, j) => (j === i ? { ...x, [k]: v } : x)));

  return (
    <Modal open onClose={onClose} title={`Acertar Guia ${d.number ?? ''}`} size="lg"
      footer={<><Button variant="outline" onClick={onClose}>Cancelar</Button>
        <Button icon={<HiOutlineDocumentText />} loading={settle.isPending} onClick={() => settle.mutate()}>Acertar e Faturar</Button></>}>
      <p className="mb-3 text-sm text-muted">
        O que <b>voltou bom</b> regressa ao armazém da loja; o <b>estragado</b> é abatido como quebra por validade. O <b>vendido</b>
        {' '}(entregue menos o que voltou) é faturado a {d.clientName} ao preço da tabela dele.
      </p>
      <div className="overflow-x-auto"><table className="min-w-full text-sm">
        <thead className="text-xs uppercase text-muted">
          <tr><th className="text-left">Artigo</th><th className="text-right">Entregue</th><th className="w-32">Voltou bom</th><th className="w-32">Estragado</th><th className="text-right">Vendido</th></tr>
        </thead>
        <tbody>
          {lines.map((l, i) => {
            const sold = Number(l.delivered ?? 0) - (parseNum(values[i].returned) ?? 0) - (parseNum(values[i].damaged) ?? 0);
            return (
              <tr key={l.id}>
                <td className="py-1">{l.productName}</td>
                <td className="text-right">{fmtNumber(l.delivered)}</td>
                <td className="px-1"><Input inputMode="decimal" value={values[i].returned} onChange={(e) => set(i, 'returned', e.target.value)} /></td>
                <td className="px-1"><Input inputMode="decimal" value={values[i].damaged} onChange={(e) => set(i, 'damaged', e.target.value)} /></td>
                <td className={`text-right font-medium ${sold < 0 ? 'text-red-600' : ''}`}>{sold < 0 ? 'a mais!' : fmtNumber(sold)}</td>
              </tr>
            );
          })}
        </tbody>
      </table></div>
    </Modal>
  );
}
