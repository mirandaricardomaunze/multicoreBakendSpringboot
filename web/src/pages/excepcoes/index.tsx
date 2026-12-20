/**
 * Excepções — equivalente a gui/sector/ExceptionsPanel.java (SectorModules.addExceptions):
 * o que a gestão deve verificar, mais grave primeiro; o período imprime em PDF.
 */
import { useState } from 'react';
import {
  HiArrowPath, HiOutlineDocumentArrowDown, HiOutlineExclamationCircle, HiOutlineExclamationTriangle, HiOutlineEyeSlash,
  HiOutlineInformationCircle, HiOutlineMagnifyingGlass, HiOutlineUsers,
} from 'react-icons/hi2';
import { Badge, Button, Card, DataTable, ErrorState, KpiCard, KpiGrid, PageHeader, Select, type Column } from '@/components/ui';
import { useApi } from '@/hooks/api';
import { openBlob, errorText } from '@/api/http';
import { sectorExceptionsApi } from '@/api/modules/sectorExceptions';
import type { ExceptionFindingDTO } from '@/contracts/generated';
import { daysAgo, fmtDate, fmtInt, today } from '@/lib/format';
import toast from 'react-hot-toast';

const PERIODS = [{ value: 7, label: 'Últimos 7 dias' }, { value: 30, label: 'Últimos 30 dias' }, { value: 90, label: 'Últimos 90 dias' }];
const SEVERITY: Record<string, { label: string; tone: 'red' | 'amber' | 'slate' }> = {
  HIGH: { label: 'ALTA', tone: 'red' }, MEDIUM: { label: 'MÉDIA', tone: 'amber' }, LOW: { label: 'BAIXA', tone: 'slate' },
};
const sevLabel = (f: ExceptionFindingDTO) => SEVERITY[f.severity ?? '']?.label ?? f.severity ?? '—';

export default function ExcepcoesPage() {
  const [days, setDays] = useState(7);
  const [severity, setSeverity] = useState('');
  const [sector, setSector] = useState('');
  const [selected, setSelected] = useState<number | null>(null);
  const [printing, setPrinting] = useState(false);
  const from = daysAgo(days);
  const to = today();
  const report = useApi(['sector', 'exceptions', from, to], () => sectorExceptionsApi.report(from, to));
  const findings = report.data?.findings ?? [];
  const rows = findings.map((f, i) => ({ ...f, _i: i }))
    .filter((f) => (!severity || f.severity === severity) && (!sector || f.sector === sector));
  const sel = selected != null ? findings[selected] : undefined;
  const operators = new Set(findings.map((f) => f.operator).filter((o) => o != null)).size;

  const exportPdf = async () => {
    setPrinting(true);
    try { await openBlob(sectorExceptionsApi.pdf(from, to)); } catch (e) { toast.error(`Não foi possível gerar o PDF: ${errorText(e)}`); } finally { setPrinting(false); }
  };

  const columns: Column<ExceptionFindingDTO & { _i: number }>[] = [
    { key: 'severity', header: 'Gravidade', value: sevLabel, render: (f) => <Badge tone={SEVERITY[f.severity ?? '']?.tone ?? 'slate'}>{sevLabel(f)}</Badge> },
    { key: 'sector', header: 'Sector' },
    { key: 'title', header: 'Controlo' },
    { key: 'operator', header: 'Operador', render: (f) => f.operator ?? '—' },
    { key: 'date', header: 'Data', render: (f) => fmtDate(f.date) },
    { key: 'reference', header: 'Referência', render: (f) => f.reference ?? '—' },
  ];

  const loading = report.isLoading ? '…' : undefined;
  return (
    <>
      <PageHeader title="Excepções" icon={<HiOutlineEyeSlash />}
        subtitle="O que a gestão deve verificar: perdas, sobras, guias sem fatura, pesos à mão, anulações, descontos e caixa." />
      <KpiGrid>
        <KpiCard label="Gravidade alta" hint="Verificar hoje" tone="red" icon={<HiOutlineExclamationCircle />} value={loading ?? fmtInt(report.data?.high)} />
        <KpiCard label="Gravidade média" hint="Verificar esta semana" tone="amber" icon={<HiOutlineExclamationTriangle />} value={loading ?? fmtInt(report.data?.medium)} />
        <KpiCard label="Gravidade baixa" hint="Para conhecimento" tone="blue" icon={<HiOutlineInformationCircle />} value={loading ?? fmtInt(report.data?.low)} />
        <KpiCard label="Operadores envolvidos" hint="Com pelo menos uma excepção" tone="slate" icon={<HiOutlineUsers />} value={loading ?? fmtInt(operators)} />
      </KpiGrid>

      {report.error ? <ErrorState error={report.error} onRetry={() => report.refetch()} /> : (
        <DataTable columns={columns} rows={rows} loading={report.isLoading} rowKey={(f) => f._i} selectedKey={selected}
          onRowClick={(f) => setSelected(f._i)} searchPlaceholder="Operador, controlo ou referência…"
          empty={<div className="py-10 text-center text-sm text-muted">Nenhuma excepção no período.</div>}
          toolbar={<>
            <Select value={days} onChange={(e) => { setDays(Number(e.target.value)); setSelected(null); }} className="w-40" options={PERIODS} />
            <Select value={severity} onChange={(e) => setSeverity(e.target.value)} className="w-32"
              options={[{ value: '', label: 'Todas' }, { value: 'HIGH', label: 'ALTA' }, { value: 'MEDIUM', label: 'MÉDIA' }, { value: 'LOW', label: 'BAIXA' }]} />
            <Select value={sector} onChange={(e) => setSector(e.target.value)} className="w-40"
              options={[{ value: '', label: 'Todos os sectores' }, ...['Geral', 'Talho', 'Padaria', 'Estaleiro'].map((s) => ({ value: s, label: s }))]} />
            <Button variant="outline" icon={<HiArrowPath />} onClick={() => report.refetch()} aria-label="Actualizar" />
            <Button variant="secondary" icon={<HiOutlineDocumentArrowDown />} loading={printing} onClick={exportPdf}>Exportar PDF</Button>
          </>} />
      )}

      <Card className="mt-4">
        <div className="flex items-start gap-3 text-sm">
          <HiOutlineMagnifyingGlass className="mt-0.5 h-5 w-5 shrink-0 text-blue-500" />
          <p>
            {sel
              ? `${sel.title}: ${sel.detail ?? ''}${sel.reference ? `  Documento: ${sel.reference}.` : ''}  Uma excepção não prova fraude: indica o que deve ser verificado.`
              : findings.length === 0 && !report.isLoading ? 'Nenhuma excepção no período.' : 'Escolha uma excepção para ver o que aconteceu.'}
          </p>
        </div>
      </Card>
    </>
  );
}
