/** IRPS retido a mais com a configuração antiga — relatório e aprovação da devolução (desktop: HrIrpsRegularizationDialog). */
import { useState } from 'react';
import { Badge, Button, ConfirmDialog, DataTable, type Column } from '@/components/ui';
import { useAction, useApi } from '@/hooks/api';
import { useSelfApproval } from '@/hooks/useAccess';
import { hrPayrollApi } from '@/api/modules/hrPayroll';
import { fmtMoney } from '@/lib/format';
import type { IrpsRegularizationRowDTO } from '@/contracts/generated';
import { HR, K, period } from './shared';

const KEY = [...HR, 'irps-regularization'];
const STATUS: Record<string, [string, 'amber' | 'blue' | 'green']> = {
  TO_APPROVE: ['Por aprovar', 'amber'],
  APPROVED: ['Aprovada — no próximo recibo', 'blue'],
  APPLIED: ['Devolvida', 'green'],
};

export default function IrpsRegularizationPanel() {
  const rows = useApi(KEY, hrPayrollApi.getIrpsRegularization);
  const [picked, setPicked] = useState<number[]>([]);
  const [confirming, setConfirming] = useState(false);
  const selfApproval = useSelfApproval();
  const toApprove = (rows.data ?? []).filter((r) => r.status === 'TO_APPROVE');
  const open = toApprove.filter((r) => !selfApproval(r.createdBy));
  // Refunds of the user's own payslips cannot be picked; when nothing else is left, the button says why.
  const onlyOwn = toApprove.length > 0 && open.length === 0 ? selfApproval(toApprove[0].createdBy) : null;
  const chosen = open.filter((r) => picked.includes(r.payslipId!));
  const total = chosen.reduce((s, r) => s + (r.difference ?? 0), 0);
  const approve = useAction(() => hrPayrollApi.approveIrpsRefunds(chosen.map((r) => r.payslipId!)), {
    success: `Devolução aprovada: ${fmtMoney(total)} entram no próximo recibo de cada colaborador.`,
    invalidate: [KEY, [...K.payslips]], onSuccess: () => { setPicked([]); setConfirming(false); },
  });
  if (!rows.isLoading && (rows.data ?? []).length === 0) return null;

  const toggle = (id: number) => setPicked(picked.includes(id) ? picked.filter((p) => p !== id) : [...picked, id]);
  const cols: Column<IrpsRegularizationRowDTO>[] = [
    {
      key: 'pick', header: '', sortable: false,
      render: (r) => (r.status === 'TO_APPROVE'
        ? <input type="checkbox" aria-label={`Seleccionar ${r.payslipNumber}`} checked={picked.includes(r.payslipId!)}
            disabled={!!selfApproval(r.createdBy)} title={selfApproval(r.createdBy) ?? undefined} onChange={() => toggle(r.payslipId!)} />
        : null),
    },
    { key: 'employeeName', header: 'Colaborador' },
    { key: 'period', header: 'Período', value: (r) => `${r.year}-${String(r.month).padStart(2, '0')}`, render: (r) => period(r.month!, r.year!) },
    { key: 'payslipNumber', header: 'Recibo' },
    { key: 'dependents', header: 'Dependentes', align: 'right' },
    { key: 'withheld', header: 'Retido', align: 'right', render: (r) => fmtMoney(r.withheld) },
    { key: 'due', header: 'Devido (art. 65-A)', align: 'right', render: (r) => fmtMoney(r.due) },
    { key: 'difference', header: 'Diferença', align: 'right', render: (r) => fmtMoney(r.difference) },
    {
      key: 'status', header: 'Estado',
      render: (r) => <Badge tone={STATUS[r.status!]?.[1] ?? 'amber'}>{STATUS[r.status!]?.[0] ?? r.status}{r.refundPayslipNumber ? ` (${r.refundPayslipNumber})` : ''}</Badge>,
    },
  ];

  return (
    <section className="card mt-4 p-3">
      <h3 className="mb-1 font-semibold">Regularização do IRPS retido a mais</h3>
      <p className="mb-3 text-sm text-muted">
        Recibos de 2026 calculados com a configuração antiga (escalões anuais a dividir por 12), comparados com a tabela do art. 65-A.
        Os dependentes são os actuais do colaborador: confirme-os com o contabilista. Os recibos emitidos não mudam; o valor aprovado
        entra como devolução no próximo recibo. A recuperação do excesso junto da AT é decisão do contabilista.
      </p>
      <DataTable columns={cols} rows={rows.data ?? []} rowKey={(r) => r.payslipId ?? 0} loading={rows.isLoading} searchPlaceholder="Colaborador ou recibo…"
        toolbar={<>
          <Button variant="outline" disabled={open.length === 0} onClick={() => setPicked(picked.length === open.length ? [] : open.map((r) => r.payslipId!))}>
            {picked.length === open.length && open.length > 0 ? 'Limpar selecção' : 'Seleccionar todos por aprovar'}
          </Button>
          <Button disabled={chosen.length === 0 && !onlyOwn} disabledReason={onlyOwn} onClick={() => setConfirming(true)}>Aprovar devolução ({chosen.length})</Button>
        </>} />
      <ConfirmDialog open={confirming} tone="primary" title="Aprovar devolução de IRPS" confirmLabel="Aprovar"
        message={`Vai aprovar a devolução de ${fmtMoney(total)} em ${chosen.length} ${chosen.length === 1 ? 'recibo' : 'recibos'}. O valor entra no próximo recibo de cada colaborador e não pode ser aprovado de novo.`}
        loading={approve.isPending} onConfirm={() => approve.mutate()} onClose={() => setConfirming(false)} />
    </section>
  );
}
