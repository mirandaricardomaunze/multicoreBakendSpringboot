/**
 * Activos & Património — AssetsPanel do desktop.
 * Inventário do imobilizado, KPIs, novo activo, cálculo de amortizações, histórico e Mapa Fiscal (Mod. 22) em PDF.
 */
import { useMemo, useState } from 'react';
import {
  HiArrowPath, HiOutlineBuildingOffice2, HiOutlineCalculator, HiOutlineChartBar, HiOutlineCircleStack, HiOutlineCube,
  HiOutlineDocumentText, HiOutlinePlus,
} from 'react-icons/hi2';
import { Badge, Button, DataTable, ErrorState, KpiCard, KpiGrid, PageHeader, Select, type Column } from '@/components/ui';
import { openBlob } from '@/api/http';
import { useAction, useApi } from '@/hooks/api';
import { useSession } from '@/auth/session';
import { assetsApi } from '@/api/modules/assets';
import { AssetCategoryValues, AssetStatusValues, type AssetDTO } from '@/contracts/generated';
import { fmtDate, fmtMoney, fmtNumber } from '@/lib/format';
import { AssetFormDialog } from './AssetFormDialog';
import { DepreciationHistoryDialog, RunDepreciationDialog } from './DepreciationDialogs';
import { CATEGORY, STATUS } from './shared';

export default function AssetsPage() {
  const q = useApi(['assets', 'list'], assetsApi.listAssets);
  const companyId = useSession((s) => s.activeCompanyId);
  const [category, setCategory] = useState('');
  const [status, setStatus] = useState('');
  const [dialog, setDialog] = useState<'new' | 'run' | null>(null);
  const [history, setHistory] = useState<AssetDTO | null>(null);
  const year = new Date().getFullYear();
  const map = useAction(() => openBlob(assetsApi.renderAssetDepreciationMap(companyId!, year)));

  const all = useMemo(() => q.data ?? [], [q.data]);
  const rows = useMemo(() => all.filter((a) => (!category || a.category === category) && (!status || a.status === status)), [all, category, status]);
  const sum = (k: 'acquisitionCost' | 'accumulatedDepreciation' | 'netBookValue') => all.reduce((s, a) => s + (a[k] ?? 0), 0);
  const active = all.filter((a) => a.status === 'ACTIVE' || a.status === 'DEPRECIATING').length;

  const columns: Column<AssetDTO>[] = [
    { key: 'assetCode', header: 'Código' },
    { key: 'name', header: 'Designação / Descrição' },
    { key: 'category', header: 'Categoria', wideOnly: true, value: (a) => (a.category ? CATEGORY[a.category].label : '—') },
    { key: 'acquisitionDate', header: 'Data Aquisição', wideOnly: true, render: (a) => fmtDate(a.acquisitionDate) },
    { key: 'acquisitionCost', header: 'Custo Aquisição', align: 'right', render: (a) => fmtMoney(a.acquisitionCost) },
    { key: 'annualDepreciationRate', header: 'Taxa Anual', wideOnly: true, align: 'right', render: (a) => (a.annualDepreciationRate != null ? `${fmtNumber(a.annualDepreciationRate * 100)}%` : '—') },
    { key: 'accumulatedDepreciation', header: 'Amort. Acumulada', align: 'right', render: (a) => fmtMoney(a.accumulatedDepreciation) },
    { key: 'netBookValue', header: 'Valor Líquido (VLC)', align: 'right', render: (a) => <span className="font-semibold">{fmtMoney(a.netBookValue)}</span> },
    { key: 'location', header: 'Localização', wideOnly: true },
    { key: 'assignedEmployee', header: 'Responsável', wideOnly: true },
    { key: 'status', header: 'Estado', value: (a) => (a.status ? STATUS[a.status].label : '—'),
      render: (a) => (a.status ? <Badge tone={STATUS[a.status].tone}>{STATUS[a.status].label}</Badge> : '—') },
  ];

  return (
    <>
      <PageHeader title="Activos & Património" subtitle="Imobilizado corpóreo e incorpóreo, amortizações e VLC (Código do IRPC)" icon={<HiOutlineBuildingOffice2 />}
        actions={<>
          <Button variant="outline" icon={<HiArrowPath />} onClick={() => q.refetch()}>Actualizar</Button>
          <Button variant="outline" icon={<HiOutlineCalculator />} onClick={() => setDialog('run')}>Calcular Quotas</Button>
          <Button variant="outline" icon={<HiOutlineDocumentText />} loading={map.isPending} disabled={companyId == null} onClick={() => map.mutate()}>Mapa Fiscal (Mod. 22)</Button>
          <Button variant="success" icon={<HiOutlinePlus />} onClick={() => setDialog('new')}>Novo Activo</Button>
        </>} />
      <KpiGrid>
        <KpiCard label="Total Imobilizado" value={fmtMoney(sum('acquisitionCost'))} hint="Custo histórico de aquisição" icon={<HiOutlineBuildingOffice2 />} tone="blue" />
        <KpiCard label="Amortizações Acumuladas" value={fmtMoney(sum('accumulatedDepreciation'))} hint="Depreciações fiscais acumuladas" icon={<HiOutlineChartBar />} tone="amber" />
        <KpiCard label="Valor Líquido (VLC)" value={fmtMoney(sum('netBookValue'))} hint="Valor contabilístico actual" icon={<HiOutlineCircleStack />} tone="green" />
        <KpiCard label="Activos Registados" value={`${active} Activos`} hint="Património sob gestão" icon={<HiOutlineCube />} tone="slate" />
      </KpiGrid>
      {q.error ? <ErrorState error={q.error} onRetry={() => q.refetch()} /> : (
        <DataTable columns={columns} rows={rows} loading={q.isLoading} onRowClick={setHistory}
          searchPlaceholder="Pesquisar activo por código, nome, local ou responsável…"
          toolbar={<>
            <Select value={category} onChange={(e) => setCategory(e.target.value)} className="w-56"
              options={[{ value: '', label: 'Todas as Categorias' }, ...AssetCategoryValues.map((c) => ({ value: c, label: CATEGORY[c].label }))]} />
            <Select value={status} onChange={(e) => setStatus(e.target.value)} className="w-48"
              options={[{ value: '', label: 'Todos os estados' }, ...AssetStatusValues.map((s) => ({ value: s, label: STATUS[s].label }))]} />
          </>} />
      )}
      <p className="mt-2 text-xs text-muted">Clique num activo para consultar o plano e as quotas de amortização.</p>
      {dialog === 'new' && <AssetFormDialog onClose={() => setDialog(null)} />}
      {dialog === 'run' && <RunDepreciationDialog onClose={() => setDialog(null)} />}
      {history && <DepreciationHistoryDialog asset={history} onClose={() => setHistory(null)} />}
    </>
  );
}
