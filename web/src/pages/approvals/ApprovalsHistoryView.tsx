/** Histórico e auditoria de aprovações — ApprovalsHistoryView do desktop. */
import { useMemo, useState } from 'react';
import { HiArrowPath } from 'react-icons/hi2';
import { Button, DataTable, DetailList, Modal, Select, StatusBadge, type Column } from '@/components/ui';
import type { ApprovalRequestDTO } from '@/contracts/generated';
import { fmtDateTime, fmtMoney } from '@/lib/format';
import { humanType } from './shared';
import { PERIOD_OPTIONS, inPeriod } from '@/lib/period';

export function ApprovalsHistoryView({ history, loading, onRefresh }: { history: ApprovalRequestDTO[]; loading: boolean; onRefresh: () => void }) {
  const [status, setStatus] = useState('');
  const [period, setPeriod] = useState('');
  const [peek, setPeek] = useState<ApprovalRequestDTO | null>(null);

  const rows = useMemo(() => history
    .filter((r) => r.status !== 'PENDING')
    .filter((r) => !status || r.status === status)
    .filter((r) => inPeriod(r.createdAt, period)), [history, status, period]);

  const comment = (r: ApprovalRequestDTO) => (r.status === 'REJECTED' ? r.rejectionReason ?? '—' : 'Validado administrativo');

  const columns: Column<ApprovalRequestDTO>[] = [
    { key: 'createdAt', header: 'Data', render: (r) => fmtDateTime(r.createdAt) },
    { key: 'documentType', header: 'Tipo Doc', value: (r) => `${humanType(r.documentType)} #${r.documentId ?? ''}` },
    { key: 'submitter', header: 'Submissor' },
    { key: 'amount', header: 'Valor', align: 'right', render: (r) => fmtMoney(r.amount) },
    { key: 'status', header: 'Estado Final', render: (r) => <StatusBadge status={r.status} /> },
    { key: 'comment', header: 'Motivo / Comentário', value: comment, className: 'max-w-xs truncate' },
  ];

  return (
    <>
      <DataTable columns={columns} rows={rows} loading={loading} onRowClick={setPeek} searchPlaceholder="Documento ou submissor…"
        toolbar={<>
          <Select value={status} onChange={(e) => setStatus(e.target.value)} placeholder="Todos os estados"
            options={[{ value: 'APPROVED', label: 'Aprovado' }, { value: 'REJECTED', label: 'Rejeitado' }]} />
          <Select value={period} onChange={(e) => setPeriod(e.target.value)} options={PERIOD_OPTIONS} />
          <Button variant="outline" size="sm" icon={<HiArrowPath />} onClick={onRefresh}>Actualizar</Button>
        </>} />
      <Modal open={!!peek} onClose={() => setPeek(null)} title={peek ? `${humanType(peek.documentType)} #${peek.documentId}` : ''} size="sm">
        {peek && (
          <div className="space-y-3">
            <div className="text-xs text-muted">Data: {fmtDateTime(peek.createdAt)}</div>
            <DetailList items={[
              ['Submissor', peek.submitter ?? '—'],
              ['Valor', fmtMoney(peek.amount)],
              ['Decisão Final', <StatusBadge status={peek.status} />],
              ['Motivo / Parecer', comment(peek)],
            ]} />
          </div>
        )}
      </Modal>
    </>
  );
}
