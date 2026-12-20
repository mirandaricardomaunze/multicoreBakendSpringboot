/** Fecho de Período — AccountingPeriodsTab + AccountingPeriodRows do desktop (últimos 12 meses). */
import { useMemo, useState } from 'react';
import { HiArrowPath, HiOutlineLockClosed, HiOutlineLockOpen } from 'react-icons/hi2';
import toast from 'react-hot-toast';
import { Badge, Button, ConfirmDialog, DataTable, ReasonDialog, type Column } from '@/components/ui';
import { useAction, useApi } from '@/hooks/api';
import { accountingApi } from '@/api/modules/accounting';
import { fmtDateTime } from '@/lib/format';
import { useIsAdmin } from './shared';

interface PeriodRow { key: string; year: number; month: number; label: string; closed: boolean; closedBy: string; closedAt: string; reopenReason: string }

export function PeriodsTab() {
  const admin = useIsAdmin();
  const q = useApi(['accounting', 'periods'], accountingApi.getPeriods);
  const [selected, setSelected] = useState<PeriodRow | null>(null);
  const [dialog, setDialog] = useState<'close' | 'reopen' | null>(null);
  const rows = useMemo<PeriodRow[]>(() => {
    const now = new Date();
    const out: PeriodRow[] = [];
    for (let i = 0; i < 12; i++) {
      const d = new Date(now.getFullYear(), now.getMonth() - i, 1);
      const year = d.getFullYear();
      const month = d.getMonth() + 1;
      const p = (q.data ?? []).find((x) => x.year === year && x.month === month);
      out.push({
        key: `${year}-${month}`, year, month, label: `${String(month).padStart(2, '0')}/${year}`, closed: !!p?.closed,
        closedBy: p?.closedBy ?? '', closedAt: p?.closedAt ? fmtDateTime(p.closedAt) : '', reopenReason: p?.reopenReason ?? '',
      });
    }
    return out;
  }, [q.data]);
  const label = selected?.label ?? '';
  const close = useAction((r: PeriodRow) => accountingApi.closePeriod(r.year, r.month), {
    success: `Mês ${label} fechado.`, invalidate: [['accounting', 'periods']], onSuccess: () => setDialog(null),
  });
  const reopen = useAction((v: { r: PeriodRow; reason: string }) => accountingApi.reopenPeriod(v.r.year, v.r.month, v.reason), {
    success: `Mês ${label} reaberto.`, invalidate: [['accounting', 'periods']], onSuccess: () => setDialog(null),
  });
  const need = (d: 'close' | 'reopen') => () => (selected ? setDialog(d) : toast('Seleccione um mês na tabela.'));

  const columns: Column<PeriodRow>[] = [
    { key: 'label', header: 'Mês', sortable: false },
    { key: 'closed', header: 'Estado', sortable: false, render: (r) => <Badge tone={r.closed ? 'red' : 'green'}>{r.closed ? 'Fechado' : 'Aberto'}</Badge> },
    { key: 'closedBy', header: 'Fechado por', sortable: false },
    { key: 'closedAt', header: 'Fechado em', sortable: false },
    { key: 'reopenReason', header: 'Motivo da última reabertura', sortable: false },
  ];
  return (
    <>
      <DataTable columns={columns} rows={rows} loading={q.isLoading} search={false} rowKey={(r) => r.key}
        onRowClick={setSelected} selectedKey={selected?.key ?? null}
        toolbar={<>
          <Button size="sm" variant="outline" icon={<HiArrowPath />} onClick={() => q.refetch()}>Actualizar</Button>
          <Button size="sm" variant="success" icon={<HiOutlineLockClosed />} onClick={need('close')}>Fechar Mês</Button>
          {admin && <Button size="sm" variant="outline" icon={<HiOutlineLockOpen />} onClick={need('reopen')}>Reabrir</Button>}
        </>} />
      <ConfirmDialog open={dialog === 'close'} onClose={() => setDialog(null)} loading={close.isPending} title={`Fechar ${label}`} confirmLabel="Fechar Mês"
        message={`Depois de fechado, não se lança na contabilidade com data de ${label} e não se anulam faturas nem recibos desse mês (corrige-se com nota de crédito).`}
        onConfirm={() => selected && close.mutate(selected)} />
      <ReasonDialog open={dialog === 'reopen'} onClose={() => setDialog(null)} loading={reopen.isPending} title={`Reabrir ${label}`} confirmLabel="Reabrir"
        onConfirm={(reason) => selected && reopen.mutate({ r: selected, reason })} />
    </>
  );
}
