/** Granel (areia, brita, pedra) — gui/sector/BulkStockPanel + BulkSettingsDialog. */
import { useState } from 'react';
import { HiOutlineCheck, HiOutlineCog6Tooth, HiOutlinePlus, HiOutlineXMark } from 'react-icons/hi2';
import { Badge, Button, ConfirmDialog, DataTable, Input, Modal, ReasonDialog, Select } from '@/components/ui';
import { useAction, useApi } from '@/hooks/api';
import { useSelfApproval } from '@/hooks/useAccess';
import { stockBulkApi } from '@/api/modules/stockBulk';
import type { BulkMeasurementDTO, BulkMeasurementMethod, BulkMeasurementRequest } from '@/contracts/generated';
import { fmtDateTime, fmtNumber, fmtPercent } from '@/lib/format';
import { ProductPicker, WarehouseSelect, toNum, useCompanyId, useIsManager, useProducts, useWarehouses } from './components';

const METHODS: Record<BulkMeasurementMethod, [string, number]> = {
  DIRECT: ['Quantidade directa', 0], BOX: ['Monte rectangular (comprimento × largura × altura)', 3],
  HEAP: ['Monte em prisma (comprimento × largura × altura ÷ 2)', 3], CONE: ['Monte em cone (diâmetro da base e altura)', 2],
};
const tone = (s?: string | null) => (s === 'PENDING_APPROVAL' ? 'amber' : s === 'REJECTED' ? 'red' : 'green');

export default function BulkTab() {
  const companyId = useCompanyId();
  const manager = useIsManager();
  const selfApproval = useSelfApproval();
  const settings = useApi(['stock', 'bulk', 'settings'], () => stockBulkApi.settings(companyId), { enabled: companyId > 0 });
  const q = useApi(['stock', 'bulk', 'measurements'], () => stockBulkApi.measurements(companyId), { enabled: companyId > 0 });
  const [status, setStatus] = useState('');
  const [measuring, setMeasuring] = useState(false);
  const [config, setConfig] = useState(false);
  const [approving, setApproving] = useState<BulkMeasurementDTO | null>(null);
  const [rejecting, setRejecting] = useState<BulkMeasurementDTO | null>(null);
  const approve = useAction((m: BulkMeasurementDTO) => stockBulkApi.approve(companyId, m.id!), {
    success: (m) => `Stock de «${m.productName}» acertado.`, invalidate: [['stock', 'bulk'], ['inventory']], onSuccess: () => setApproving(null),
  });
  const reject = useAction(({ m, reason }: { m: BulkMeasurementDTO; reason: string }) => stockBulkApi.reject(companyId, m.id!, reason), {
    success: (m) => `Medição de «${m.productName}» rejeitada.`, invalidate: [['stock', 'bulk']], onSuccess: () => setRejecting(null),
  });
  const rows = (q.data ?? []).filter((m) => !status || m.status === status);
  return (
    <>
      {settings.data && settings.data.length === 0 && (
        <p className="mb-3 rounded-lg bg-blue-50 p-3 text-sm text-blue-800 dark:bg-blue-900/30 dark:text-blue-200">
          Ainda não há produtos a granel. Defina os produtos medidos no monte (areia, brita, pedra) e a perda natural aceite em «Produtos a Granel».
        </p>
      )}
      <DataTable<BulkMeasurementDTO> rows={rows} loading={q.isLoading} searchPlaceholder="Produto ou armazém…"
        toolbar={<>
          <Select value={status} onChange={(e) => setStatus(e.target.value)} placeholder="Todos os estados"
            options={[{ value: 'PENDING_APPROVAL', label: 'Pendente de aprovação' }, { value: 'APPLIED', label: 'Concluído' }, { value: 'REJECTED', label: 'Rejeitado' }, { value: 'NO_DIFFERENCE', label: 'Sem diferença' }]} />
          {manager && <Button variant="outline" icon={<HiOutlineCog6Tooth />} onClick={() => setConfig(true)}>Produtos a Granel</Button>}
          <Button variant="success" icon={<HiOutlinePlus />} disabled={!settings.data?.length} onClick={() => setMeasuring(true)}>Nova Medição</Button>
        </>}
        columns={[
          { key: 'measuredAt', header: 'Data', render: (m) => fmtDateTime(m.measuredAt) },
          { key: 'productName', header: 'Produto' }, { key: 'warehouseName', header: 'Armazém' },
          { key: 'measuredQuantity', header: 'Medido', align: 'right', render: (m) => `${fmtNumber(m.measuredQuantity)} ${m.baseUnitCode ?? ''}` },
          { key: 'pendingPickup', header: 'Por levantar', align: 'right', render: (m) => fmtNumber(m.pendingPickup) },
          { key: 'systemQuantity', header: 'Sistema', align: 'right', render: (m) => fmtNumber(m.systemQuantity) },
          { key: 'difference', header: 'Diferença', align: 'right', render: (m) => fmtNumber(m.difference) },
          { key: 'differencePercent', header: '%', align: 'right', render: (m) => fmtPercent(m.differencePercent) },
          { key: 'status', header: 'Estado', render: (m) => <Badge tone={tone(m.status)}>{m.statusLabel ?? m.status}</Badge> },
          { key: 'a', header: '', sortable: false, render: (m) => m.status === 'PENDING_APPROVAL' && manager && (
            <div className="flex gap-1">
              <Button size="xs" variant="success" icon={<HiOutlineCheck />} disabledReason={selfApproval(m.measuredBy)} onClick={() => setApproving(m)}>Aprovar</Button>
              <Button size="xs" variant="danger" icon={<HiOutlineXMark />} disabledReason={selfApproval(m.measuredBy)} onClick={() => setRejecting(m)}>Rejeitar</Button>
            </div>
          ) },
        ]} />
      {measuring && <MeasureModal onClose={() => setMeasuring(false)} />}
      {config && <SettingsModal onClose={() => setConfig(false)} />}
      <ConfirmDialog open={!!approving} onClose={() => setApproving(null)} tone="success" title="Aprovar Medição" confirmLabel="Confirmar" loading={approve.isPending}
        message={`Acertar o stock de ${approving?.productName} em ${fmtNumber(approving?.difference)} ${approving?.baseUnitCode ?? ''}?`} onConfirm={() => approving && approve.mutate(approving)} />
      <ReasonDialog open={!!rejecting} onClose={() => setRejecting(null)} title="Rejeitar Medição" label="Motivo (ex.: medir de novo)" loading={reject.isPending}
        onConfirm={(reason) => rejecting && reject.mutate({ m: rejecting, reason })} />
    </>
  );
}

function MeasureModal({ onClose }: { onClose: () => void }) {
  const companyId = useCompanyId();
  const settings = useApi(['stock', 'bulk', 'settings'], () => stockBulkApi.settings(companyId));
  const warehouses = useWarehouses();
  const [productId, setProductId] = useState('');
  const [wid, setWid] = useState<number | null>(null);
  const [method, setMethod] = useState<BulkMeasurementMethod>('DIRECT');
  const [quantity, setQuantity] = useState('');
  const [d, setD] = useState(['', '', '']);
  const [notes, setNotes] = useState('');
  const [result, setResult] = useState<BulkMeasurementDTO | null>(null);
  const dims = METHODS[method][1];
  const labels = method === 'CONE' ? ['Diâmetro da base (m)', 'Altura (m)'] : ['Comprimento (m)', 'Largura (m)', 'Altura (m)'];
  const request = (): BulkMeasurementRequest => {
    const pid = Number(productId || settings.data?.[0]?.productId);
    const w = wid ?? warehouses.data?.[0]?.id;
    if (!pid || !w) throw new Error('Escolha o produto a granel e o armazém.');
    return {
      companyId, productId: pid, warehouseId: w, method, quantity: method === 'DIRECT' ? toNum(quantity) : null,
      dimension1: dims >= 1 ? toNum(d[0]) : null, dimension2: dims >= 2 ? toNum(d[1]) : null, dimension3: dims >= 3 ? toNum(d[2]) : null,
      notes: notes.trim() || null,
    };
  };
  const preview = useAction(() => stockBulkApi.preview(request()), { onSuccess: setResult });
  const record = useAction(() => stockBulkApi.record(request()), {
    success: (m) => `Medição de «${m.productName}» registada${m.status === 'APPLIED' ? ' e stock acertado.' : m.status === 'PENDING_APPROVAL' ? ': aguarda aprovação de um gestor.' : '.'}`,
    invalidate: [['stock', 'bulk'], ['inventory']], onSuccess: onClose,
  });
  return (
    <Modal open onClose={onClose} title="Nova Medição de Granel" size="md"
      footer={<><Button variant="outline" onClick={() => preview.mutate()} loading={preview.isPending} className="mr-auto">Pré-visualizar</Button>
        <Button variant="outline" onClick={onClose}>Cancelar</Button><Button loading={record.isPending} onClick={() => record.mutate()}>Registar Medição</Button></>}>
      <p className="mb-3 text-sm text-muted">Dentro da tolerância o stock é acertado já; acima, espera por um gestor.</p>
      <div className="form-flow">
        <Select label="Produto a granel" value={productId || String(settings.data?.[0]?.productId ?? '')} onChange={(e) => { setProductId(e.target.value); setResult(null); }}
          options={(settings.data ?? []).map((s) => ({ value: s.productId!, label: `${s.productName} (${s.baseUnitCode ?? ''})` }))} />
        <WarehouseSelect warehouses={warehouses.data ?? []} value={wid ?? warehouses.data?.[0]?.id ?? null} onChange={(v) => { setWid(v); setResult(null); }} />
        <Select label="Como foi medido" value={method} onChange={(e) => { setMethod(e.target.value as BulkMeasurementMethod); setResult(null); }}
          options={Object.entries(METHODS).map(([v, [l]]) => ({ value: v, label: l }))} />
        {method === 'DIRECT'
          ? <Input label="Quantidade medida" inputMode="decimal" value={quantity} onChange={(e) => { setQuantity(e.target.value); setResult(null); }} />
          : <div className={`grid gap-2 ${dims === 3 ? 'grid-cols-3' : 'grid-cols-2'}`}>
            {labels.slice(0, dims).map((l, i) => <Input key={l} label={l} inputMode="decimal" value={d[i]} onChange={(e) => { const n = [...d]; n[i] = e.target.value; setD(n); setResult(null); }} />)}
          </div>}
        <Input label="Observações" placeholder="Opcional (ex.: monte junto ao portão)" value={notes} onChange={(e) => setNotes(e.target.value)} />
        <div className="rounded-lg bg-thead p-3 text-sm">
          {result ? <>
            {result.volumeM3 != null && <div>Volume: <b>{fmtNumber(result.volumeM3)} m³</b></div>}
            <div>Medido: <b>{fmtNumber(result.measuredQuantity)} {result.baseUnitCode}</b> · Por levantar: {fmtNumber(result.pendingPickup)} · Sistema: {fmtNumber(result.systemQuantity)}</div>
            <div>Diferença: <b>{fmtNumber(result.difference)}</b> ({fmtPercent(result.differencePercent)}) · tolerância {fmtPercent(result.tolerancePercent)} — {result.withinTolerance ? 'dentro da tolerância' : 'acima da tolerância: aguarda gestor'}</div>
          </> : 'Meça o monte e carregue em Pré-visualizar.'}
        </div>
      </div>
    </Modal>
  );
}

function SettingsModal({ onClose }: { onClose: () => void }) {
  const companyId = useCompanyId();
  const products = useProducts();
  const settings = useApi(['stock', 'bulk', 'settings'], () => stockBulkApi.settings(companyId));
  const [productId, setProductId] = useState<number | null>(null);
  const [tol, setTol] = useState('');
  const save = useAction(() => {
    if (!productId) throw new Error('Escolha o produto.');
    return stockBulkApi.saveSetting(companyId, productId, toNum(tol));
  }, { success: 'Produto a granel guardado.', invalidate: [['stock', 'bulk', 'settings']], onSuccess: () => { setProductId(null); setTol(''); } });
  return (
    <Modal open onClose={onClose} title="Produtos a Granel" size="lg" footer={<Button variant="outline" onClick={onClose}>Fechar</Button>}>
      <p className="mb-3 text-sm text-muted">Escolha os produtos medidos no monte e a tolerância de perda natural (%).</p>
      <div className="form-flow mb-3">
        <ProductPicker products={products.data ?? []} value={productId} onChange={(p) => { setProductId(p?.id ?? null); setTol(String(settings.data?.find((s) => s.productId === p?.id)?.tolerancePercent ?? '')); }} label="Produto" />
        <Input label="Tolerância (%)" inputMode="decimal" value={tol} onChange={(e) => setTol(e.target.value)} />
        <Button loading={save.isPending} onClick={() => save.mutate()}>Guardar</Button>
      </div>
      <DataTable search={false} dense rows={settings.data ?? []} rowKey={(s) => s.productId ?? 0} columns={[
        { key: 'productSku', header: 'SKU' }, { key: 'productName', header: 'Produto' }, { key: 'baseUnitCode', header: 'Unidade' },
        { key: 'tolerancePercent', header: 'Tolerância', align: 'right', render: (s) => fmtPercent(s.tolerancePercent) },
        { key: 'a', header: '', sortable: false, render: (s) => <Button size="xs" variant="outline" onClick={() => { setProductId(s.productId ?? null); setTol(String(s.tolerancePercent ?? '')); }}>Editar</Button> },
      ]} />
    </Modal>
  );
}
