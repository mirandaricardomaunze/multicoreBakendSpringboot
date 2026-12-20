/** Log de Auditoria Geral — separador de auditoria do ConfigPanel (AuditApiClient.getLogPage). */
import { useMemo, useState } from 'react';
import { HiArrowPath } from 'react-icons/hi2';
import { Button, DataTable, DetailList, ErrorState, Input, Modal, Pager, Select, type Column, FilterBar } from '@/components/ui';
import { useApi } from '@/hooks/api';
import { auditApi } from '@/api/modules/audit';
import type { AuditLogDTO } from '@/contracts/generated';
import { fmtDateTime } from '@/lib/format';
import { PERIOD_OPTIONS, inPeriod } from '@/lib/period';
import { auditActionLabel } from './auditLabels';

const PAGE_SIZE = 50;

export function AuditLogTab() {
  const [page, setPage] = useState(0);
  const [search, setSearch] = useState('');
  const [applied, setApplied] = useState('');
  const [period, setPeriod] = useState('');
  const [peek, setPeek] = useState<AuditLogDTO | null>(null);
  const q = useApi(['config', 'audit', page, applied], () => auditApi.getLogPage(page, PAGE_SIZE, applied));

  const rows = useMemo(() => (q.data?.items ?? []).filter((l) => inPeriod(l.eventTime, period)), [q.data, period]);
  const apply = () => { setPage(0); if (search.trim() === applied) q.refetch(); else setApplied(search.trim()); };

  const columns: Column<AuditLogDTO>[] = [
    { key: 'eventTime', header: 'Data/Hora', render: (l) => fmtDateTime(l.eventTime) },
    { key: 'username', header: 'Utilizador' },
    { key: 'action', header: 'Acção', value: (l) => auditActionLabel(l.action) },
    { key: 'details', header: 'Detalhes', className: 'max-w-xl truncate' },
  ];

  return (
    <>
      <FilterBar className="mb-3">
        <Input placeholder="Utilizador, acção ou detalhe… (Enter procura em todo o histórico)" value={search}
          onChange={(e) => setSearch(e.target.value)} onKeyDown={(e) => e.key === 'Enter' && apply()} containerClassName="w-full max-w-md" />
        <Select value={period} onChange={(e) => setPeriod(e.target.value)} options={PERIOD_OPTIONS} />
        <Button size="sm" variant="outline" icon={<HiArrowPath />} loading={q.isFetching} onClick={apply}>Actualizar</Button>
      </FilterBar>
      {q.error ? <ErrorState error={q.error} onRetry={() => q.refetch()} /> : (
        <>
          <DataTable columns={columns} rows={rows} loading={q.isLoading} search={false} pageSize={PAGE_SIZE}
            rowKey={(l, i) => `${l.eventTime}-${i}`} onRowClick={setPeek} />
          <Pager page={page} totalPages={q.data?.totalPages ?? 0} totalElements={q.data?.totalElements} onChange={setPage} />
        </>
      )}
      <Modal open={!!peek} onClose={() => setPeek(null)} size="sm" title={peek ? auditActionLabel(peek.action) : ''}>
        {peek && <>
          <DetailList items={[['Data/Hora', fmtDateTime(peek.eventTime)], ['Utilizador', peek.username ?? '—'], ['IP', peek.ipAddress ?? '—']]} />
          <p className="mt-3 whitespace-pre-wrap text-sm">{peek.details}</p>
        </>}
      </Modal>
    </>
  );
}
