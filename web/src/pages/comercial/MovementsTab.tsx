/**
 * Movimentos — CommercialMovementsPanel + CommercialMovementsDataCoordinator/OperationsCoordinator do desktop:
 * vista unificada de todos os documentos comerciais e operacionais (GET /api/movimentos) com impressão da tabela.
 */
import { useMemo, useState } from 'react';
import { HiOutlineArrowPath, HiOutlinePrinter } from 'react-icons/hi2';
import { Button, DataTable, DateRangeFields, SearchInput, Select, StatusBadge, type Column, FilterBar } from '@/components/ui';
import { useApi } from '@/hooks/api';
import { comercialCoreApi } from '@/api/modules/comercialCore';
import { comercialMovimentosApi } from '@/api/modules/comercialMovimentos';
import { fmtDate, fmtMoney, fmtNumber } from '@/lib/format';
import { statusLabel } from '@/lib/labels';
import type { MovimentoDTO, MovimentoTipo } from '@/contracts/generated';
import { openPdf, type CommercialLookups } from './shared';

export const MOVIMENTO_LABELS: Record<MovimentoTipo, string> = {
  FATURA: 'Fatura', VENDA_POS: 'Venda POS', COTACAO: 'Cotação', ENCOMENDA: 'Encomenda', GUIA_REMESSA: 'Guia de Remessa',
  NOTA_CREDITO: 'Nota de Crédito', NOTA_DEBITO: 'Nota de Débito', RECIBO: 'Recibo', TRANSFERENCIA: 'Transferência', INVENTARIO: 'Inventário',
};
const tipoLabel = (t?: MovimentoTipo | null) => (t ? MOVIMENTO_LABELS[t] : '—');

export default function MovementsTab({ lookups }: { lookups: CommercialLookups }) {
  const [q, setQ] = useState('');
  const [from, setFrom] = useState('');
  const [to, setTo] = useState('');
  const [tipo, setTipo] = useState('');
  const [product, setProduct] = useState('');
  const [warehouse, setWarehouse] = useState('');
  // A pesquisa de texto e as datas também vão ao servidor, como no MovimentosApiClient.listar.
  const list = useApi(['comercial', 'movimentos', q.trim(), from, to], () => comercialMovimentosApi.listar(q, from || null, to || null));

  const rows = useMemo(() => (list.data ?? []).filter((m) => {
    if (tipo && m.tipo !== tipo) return false;
    if (product && !(m.artigos ?? '').toLowerCase().includes(product.toLowerCase())) return false;
    if (warehouse && !(m.armazem ?? '').toLowerCase().includes(warehouse.toLowerCase())) return false;
    return true;
  }), [list.data, tipo, product, warehouse]);
  const sumQty = rows.reduce((a, m) => a + (m.quantidade ?? 0), 0);
  const sumVal = rows.reduce((a, m) => a + (m.total ?? 0), 0);

  const print = () => {
    const parts = ['Movimentos Globais'];
    if (warehouse) parts.push(`Armazém: ${warehouse}`);
    if (product) parts.push(`Artigo: ${product}`);
    if (tipo) parts.push(tipoLabel(tipo as MovimentoTipo));
    if (from || to) parts.push(`${from ? fmtDate(from) : '…'} a ${to ? fmtDate(to) : '…'}`);
    void openPdf(comercialCoreApi.renderTable({
      title: parts.join(' — '),
      headers: ['Tipo', 'Nº', 'Cliente / Destino', 'Artigos', 'Qtd', 'Armazém', 'Data', 'Estado', 'Total'],
      rows: rows.map((m) => [tipoLabel(m.tipo), m.numero ?? '', m.cliente ?? '', m.artigos ?? '', fmtNumber(m.quantidade), m.armazem ?? '',
        fmtDate(m.data), statusLabel(m.estado), fmtMoney(m.total)]),
    }));
  };

  const columns: Column<MovimentoDTO>[] = [
    { key: 'tipo', header: 'Tipo', value: (m) => tipoLabel(m.tipo) },
    { key: 'numero', header: 'Nº' },
    { key: 'cliente', header: 'Cliente / Destino' },
    { key: 'artigos', header: 'Artigos', wideOnly: true, className: 'max-w-xs truncate' },
    { key: 'quantidade', header: 'Qtd', wideOnly: true, align: 'right', value: (m) => m.quantidade, render: (m) => fmtNumber(m.quantidade) },
    { key: 'armazem', header: 'Armazém', wideOnly: true },
    { key: 'data', header: 'Data', value: (m) => m.data, render: (m) => fmtDate(m.data) },
    { key: 'estado', header: 'Estado', value: (m) => m.estado, render: (m) => <StatusBadge status={m.estado} /> },
    { key: 'total', header: 'Total', align: 'right', value: (m) => m.total, render: (m) => fmtMoney(m.total) },
  ];
  return (
    <>
      {/* The tab label already names the screen: the title stays for screen readers and its buttons join the filter bar, so the table starts higher (WEB_UI_CONSISTENCY_SPEC §5). */}
      <h2 className="sr-only">Movimentos — Todos os Documentos Comerciais &amp; Operacionais</h2>
      <FilterBar actions={<>
          <Button variant="outline" icon={<HiOutlineArrowPath />} onClick={() => void list.refetch()}>Actualizar</Button>
          <Button variant="secondary" icon={<HiOutlinePrinter />} onClick={print}>Imprimir movimentos</Button>
      </>}>
        <SearchInput value={q} onChange={setQ} placeholder="Nº, cliente, artigo ou armazém…" className="w-64" />
        <Select value={product} onChange={(e) => setProduct(e.target.value)} className="w-48"
          options={[{ value: '', label: 'Todos os artigos' }, ...[...new Set(lookups.products.map((p) => p.name ?? '').filter(Boolean))].map((n) => ({ value: n, label: n }))]} />
        <Select value={warehouse} onChange={(e) => setWarehouse(e.target.value)} className="w-44"
          options={[{ value: '', label: 'Todos os armazéns' }, ...lookups.warehouses.map((w) => ({ value: w.name ?? '', label: w.name ?? '' }))]} />
        <Select value={tipo} onChange={(e) => setTipo(e.target.value)} className="w-44"
          options={[{ value: '', label: 'Todos os tipos' }, ...(Object.keys(MOVIMENTO_LABELS) as MovimentoTipo[]).map((t) => ({ value: t, label: MOVIMENTO_LABELS[t] }))]} />
        <DateRangeFields from={from} to={to} onFrom={setFrom} onTo={setTo} />
      </FilterBar>
      <div className="h-3" />
      <DataTable columns={columns} rows={rows} loading={list.isLoading} search={false} rowKey={(m, i) => `${m.tipo}-${m.documentId ?? i}`} />
      <p className="mt-2 text-xs text-muted">
        {rows.length} {rows.length === 1 ? 'documento' : 'documentos'} · Qtd {fmtNumber(sumQty)} · Valor {fmtMoney(sumVal)}
      </p>
    </>
  );
}
