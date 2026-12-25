/**
 * Central de Auditoria Forense & Controlo de Fraude — ForensicAuditPanel do desktop.
 * KPIs de risco, filtros (período, severidade, categoria, operador), grelha de ocorrências,
 * ficha completa da anomalia e dossiê PDF.
 */
import { useState } from 'react';
import {
  HiArrowPath, HiOutlineClipboardDocumentCheck, HiOutlineDocumentArrowDown, HiOutlineExclamationCircle, HiOutlineExclamationTriangle, HiOutlineShieldCheck,
} from 'react-icons/hi2';
import toast from 'react-hot-toast';
import { Button, DataTable, ErrorState, Input, KpiCard, KpiGrid, PageHeader, Select, type Column, toastWarning, FilterBar } from '@/components/ui';
import { useApi } from '@/hooks/api';
import { errorText, openBlob } from '@/api/http';
import { forensicAuditApi, type ForensicFilters } from '@/api/modules/audit';
import type { ForensicAnomalyDTO, ForensicCategory, ForensicSeverity } from '@/contracts/generated';
import { daysAgo, fmtDateTime, fmtMoney, today } from '@/lib/format';
import { ForensicAnomalyDetailsDialog } from './ForensicAnomalyDetailsDialog';
import { CATEGORY_OPTIONS, SEVERITY_LABELS, SeverityBadge } from './severity';

export default function AuditoriaForensePage() {
  const [draft, setDraft] = useState<ForensicFilters>({ startDate: daysAgo(30), endDate: today(), severity: null, category: null, operator: '' });
  const [filters, setFilters] = useState<ForensicFilters>(draft);
  const [detail, setDetail] = useState<ForensicAnomalyDTO | null>(null);
  const [pdfBusy, setPdfBusy] = useState(false);

  const q = useApi(['forensic', filters], () => forensicAuditApi.getSummary(filters));
  const s = q.data;

  const apply = () => {
    if (JSON.stringify(draft) === JSON.stringify(filters)) q.refetch();
    else setFilters({ ...draft });
  };

  const emitPdf = async () => {
    setPdfBusy(true);
    try {
      const blob = await forensicAuditApi.getPdf(draft);
      if (!blob || blob.size === 0) toastWarning('Dossiê PDF vazio devolvido pelo servidor.');
      else await openBlob(Promise.resolve(blob));
    } catch (e) {
      toast.error(`Não foi possível gerar PDF forense: ${errorText(e)}`);
    } finally {
      setPdfBusy(false);
    }
  };

  const columns: Column<ForensicAnomalyDTO>[] = [
    { key: 'timestamp', header: 'Data/Hora', render: (a) => fmtDateTime(a.timestamp) },
    { key: 'severity', header: 'Severidade', align: 'center', render: (a) => <SeverityBadge severity={a.severity} /> },
    { key: 'categoryLabel', header: 'Categoria', wideOnly: true },
    { key: 'documentOrReference', header: 'Referência' },
    { key: 'operator', header: 'Operador', wideOnly: true },
    { key: 'financialImpact', header: 'Impacto (MT)', align: 'right', render: (a) => fmtMoney(a.financialImpact ?? 0) },
    { key: 'details', header: 'Detalhes / Ocorrência', className: 'max-w-xs truncate' },
    { key: 'recommendation', header: 'Recomendação Preventiva', wideOnly: true, className: 'max-w-xs truncate' },
  ];

  return (
    <>
      <PageHeader title="Central de Auditoria Forense & Controlo de Fraude" icon={<HiOutlineShieldCheck />}
        subtitle="Detecção analítica de faturas canceladas, quebras anormais, desvios e concessão de descontos" />
      <KpiGrid>
        <KpiCard label="Risco financeiro total" value={fmtMoney(s?.totalFinancialRisk ?? 0)} hint="Exposição apurada em auditoria" icon={<HiOutlineShieldCheck />} tone="red" />
        <KpiCard label="Ocorrências críticas" value={s?.criticalCount ?? 0} hint="Cancelamentos e desvios graves" icon={<HiOutlineExclamationCircle />} tone="red" />
        <KpiCard label="Ocorrências suspeitas" value={s?.suspiciousCount ?? 0} hint="Operações com padrão atípico" icon={<HiOutlineExclamationTriangle />} tone="amber" />
        <KpiCard label="Índice de conformidade" value={s?.complianceScore ?? '100%'} hint="Score global de controlo interno" icon={<HiOutlineClipboardDocumentCheck />} tone="green" />
      </KpiGrid>

      <FilterBar className="card mb-3 p-3">
        <Input label="Início" type="date" value={draft.startDate ?? ''} onChange={(e) => setDraft({ ...draft, startDate: e.target.value })} containerClassName="w-40" />
        <Input label="Fim" type="date" value={draft.endDate ?? ''} onChange={(e) => setDraft({ ...draft, endDate: e.target.value })} containerClassName="w-40" />
        <Select label="Severidade" value={draft.severity ?? ''} placeholder="Todas Severidades" containerClassName="w-44"
          onChange={(e) => setDraft({ ...draft, severity: (e.target.value || null) as ForensicSeverity | null })}
          options={(Object.keys(SEVERITY_LABELS) as ForensicSeverity[]).map((k) => ({ value: k, label: SEVERITY_LABELS[k] }))} />
        <Select label="Categoria" value={draft.category ?? ''} placeholder="Todas Categorias" containerClassName="w-56"
          onChange={(e) => setDraft({ ...draft, category: (e.target.value || null) as ForensicCategory | null })} options={CATEGORY_OPTIONS} />
        <Input label="Operador" placeholder="Operador..." value={draft.operator ?? ''} containerClassName="w-40"
          onChange={(e) => setDraft({ ...draft, operator: e.target.value })} onKeyDown={(e) => e.key === 'Enter' && apply()} />
        <div className="ml-auto flex gap-2">
          <Button variant="outline" icon={<HiArrowPath />} loading={q.isFetching} onClick={apply}>Actualizar</Button>
          <Button icon={<HiOutlineDocumentArrowDown />} loading={pdfBusy} onClick={emitPdf} title="Emitir Dossiê de Auditoria Forense em PDF A4">Dossiê PDF</Button>
        </div>
      </FilterBar>

      {q.error ? <ErrorState error={q.error} onRetry={() => q.refetch()} /> : (
        <DataTable columns={columns} rows={s?.anomalies ?? []} loading={q.isLoading} onRowClick={setDetail}
          searchPlaceholder="Pesquisar ocorrências…"
          empty={<div className="py-10 text-center text-sm text-muted">Sem ocorrências de auditoria para os filtros seleccionados.</div>} />
      )}

      <ForensicAnomalyDetailsDialog anomaly={detail} onClose={() => setDetail(null)} />
    </>
  );
}
