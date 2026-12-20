/** Separador Descontos — HRDeductionsPanel + HrDeductionFormDialog (adiantamentos, empréstimos, descontos recorrentes). */
import { useEffect, useMemo, useState } from 'react';
import { Badge, Button, ConfirmDialog, DataTable, FormGrid, Input, Modal, Select, type Column } from '@/components/ui';
import { useAction, useApi } from '@/hooks/api';
import { hrExpensesApi } from '@/api/modules/hrExpenses';
import { fmtDate, fmtMoney } from '@/lib/format';
import type { CreatePayrollDeductionRequest, PayrollDeductionDTO } from '@/contracts/generated';
import { EmployeeSelect, FormError, HR, K, RowMenu, blank, num, useEmployees } from './shared';

type Kind = 'ADIANTAMENTO' | 'EMPRESTIMO' | 'RECORRENTE';
const KIND_LABELS: Record<Kind, string> = { ADIANTAMENTO: 'Adiantamento', EMPRESTIMO: 'Empréstimo', RECORRENTE: 'Desconto recorrente' };
const TITLES: Record<Kind, string> = { ADIANTAMENTO: 'Novo adiantamento', EMPRESTIMO: 'Novo empréstimo', RECORRENTE: 'Novo desconto recorrente' };
const statusOf = (d: PayrollDeductionDTO) => (!d.active ? 'Desactivado' : d.settled ? 'Liquidado' : 'Activo');

export default function DeductionsTab() {
  const deductions = useApi([...K.deductions], hrExpensesApi.getDeductions);
  const [kind, setKind] = useState('');
  const [status, setStatus] = useState('');
  const [creating, setCreating] = useState<Kind | null>(null);
  const [stopping, setStopping] = useState<PayrollDeductionDTO | null>(null);
  const stop = useAction((d: PayrollDeductionDTO) => hrExpensesApi.deactivateDeduction(d.id!), {
    success: 'Desconto desactivado.', invalidate: [[...K.deductions]], onSuccess: () => setStopping(null),
  });
  const rows = useMemo(() => (deductions.data ?? []).filter((d) => (!kind || d.kind === kind) && (!status || statusOf(d) === status)), [deductions.data, kind, status]);

  const cols: Column<PayrollDeductionDTO>[] = [
    { key: 'id', header: 'ID' },
    { key: 'employeeName', header: 'Colaborador' },
    { key: 'kindLabel', header: 'Tipo' },
    { key: 'description', header: 'Descrição' },
    { key: 'principalAmount', header: 'Capital', align: 'right', render: (d) => fmtMoney(d.principalAmount) },
    { key: 'installmentAmount', header: 'Prestação', align: 'right', render: (d) => fmtMoney(d.installmentAmount) },
    { key: 'appliedAmount', header: 'Descontado', align: 'right', render: (d) => fmtMoney(d.appliedAmount) },
    { key: 'outstandingAmount', header: 'Em dívida', align: 'right', render: (d) => fmtMoney(d.outstandingAmount) },
    { key: 'startDate', header: 'Início', render: (d) => fmtDate(d.startDate) },
    { key: 'status', header: 'Estado', value: statusOf, render: (d) => <Badge tone={!d.active ? 'slate' : d.settled ? 'green' : 'blue'}>{statusOf(d)}</Badge> },
    { key: 'actions', header: '', align: 'right', sortable: false, render: (d) => (d.active ? <Button size="xs" variant="danger" onClick={() => setStopping(d)}>Desactivar</Button> : null) },
  ];
  const outstanding = stopping?.outstandingAmount ?? 0;

  return (
    <>
      <DataTable columns={cols} rows={rows} loading={deductions.isLoading} searchPlaceholder="Colaborador ou descrição…"
        toolbar={<>
          <Select value={kind} onChange={(e) => setKind(e.target.value)} placeholder="Todos os tipos" options={Object.entries(KIND_LABELS).map(([value, label]) => ({ value, label }))} />
          <Select value={status} onChange={(e) => setStatus(e.target.value)} placeholder="Todos os estados" options={['Activo', 'Liquidado', 'Desactivado'].map((s) => ({ value: s, label: s }))} />
          <RowMenu label="Novo desconto" items={[
            { label: 'Adiantamento salarial', onClick: () => setCreating('ADIANTAMENTO') },
            { label: 'Empréstimo', onClick: () => setCreating('EMPRESTIMO') },
            { label: 'Desconto recorrente', onClick: () => setCreating('RECORRENTE') },
          ]} />
        </>} />
      <DeductionFormModal kind={creating} onClose={() => setCreating(null)} />
      <ConfirmDialog open={!!stopping} onClose={() => setStopping(null)} loading={stop.isPending} title="Desactivar desconto" confirmLabel="Desactivar"
        message={`Desactivar "${stopping?.description ?? ''}" de ${stopping?.employeeName ?? ''}?${outstanding > 0 ? ` Ficam ${fmtMoney(outstanding)} por liquidar, que deixam de ser descontados.` : ''}`}
        onConfirm={() => stopping && stop.mutate(stopping)} />
    </>
  );
}

function DeductionFormModal({ kind, onClose }: { kind: Kind | null; onClose: () => void }) {
  const employees = useEmployees();
  const recurring = kind === 'RECORRENTE', loan = kind === 'EMPRESTIMO';
  const firstDay = () => { const d = new Date(); return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-01`; };
  const defaultDesc = (k: Kind) => (k === 'ADIANTAMENTO' ? `Adiantamento de ${new Date().getMonth() + 1}/${new Date().getFullYear()}` : k === 'EMPRESTIMO' ? 'Empréstimo' : '');
  const [employeeId, setEmployeeId] = useState<number | ''>('');
  const [f, setF] = useState({ description: '', principal: '0', installment: '0', installments: 1, start: firstDay(), end: '', notes: '' });
  const [error, setError] = useState<string | null>(null);
  useEffect(() => {
    if (!kind) return;
    setEmployeeId(''); setError(null);
    setF({ description: defaultDesc(kind), principal: '0', installment: '0', installments: kind === 'EMPRESTIMO' ? 6 : 1, start: firstDay(), end: '', notes: '' });
  }, [kind]);
  const emp = (employees.data ?? []).find((e) => e.id === employeeId);
  const save = useAction((req: CreatePayrollDeductionRequest) => hrExpensesApi.createDeduction(req), {
    success: () => (kind === 'ADIANTAMENTO'
      ? `Adiantamento a «${emp?.name}» registado. O valor saiu da tesouraria e será descontado no recibo do período.`
      : kind === 'EMPRESTIMO'
        ? `Empréstimo a «${emp?.name}» registado. O capital saiu da tesouraria e as prestações são descontadas nos recibos seguintes.`
        : `Desconto recorrente de «${emp?.name}» registado.`),
    invalidate: [[...HR]], onSuccess: onClose,
  });
  const submit = () => {
    if (!employeeId) return setError('Seleccione o colaborador.');
    save.mutate({
      employeeId, kind, description: f.description.trim(),
      principalAmount: recurring ? null : num(f.principal), installmentAmount: recurring ? num(f.installment) : null,
      installments: recurring ? null : f.installments, startDate: f.start || null, endDate: recurring ? (f.end || null) : null, notes: blank(f.notes),
    });
  };
  return (
    <Modal open={!!kind} onClose={onClose} title={kind ? TITLES[kind] : ''}
      footer={<><Button variant="outline" onClick={onClose}>Cancelar</Button><Button loading={save.isPending} onClick={submit}>Registar</Button></>}>
      <p className="mb-3 text-sm text-muted">{recurring ? 'Desconta enquanto estiver activo e dentro da vigência. Não sai dinheiro da caixa.' : 'O valor sai da tesouraria agora e volta pelos recibos seguintes.'}</p>
      <FormGrid>
        <EmployeeSelect employees={employees.data ?? []} value={employeeId} onChange={setEmployeeId} />
        <Input label="Descrição" value={f.description} onChange={(e) => setF({ ...f, description: e.target.value })} />
        {recurring ? (
          <>
            <Input label="Valor por recibo (MT)" inputMode="decimal" value={f.installment} onChange={(e) => setF({ ...f, installment: e.target.value })} />
            <Input label="Início" type="date" value={f.start} onChange={(e) => setF({ ...f, start: e.target.value })} />
            <Input label="Fim (vazio = sem fim)" type="date" value={f.end} onChange={(e) => setF({ ...f, end: e.target.value })} />
          </>
        ) : (
          <>
            <Input label="Valor entregue (MT)" inputMode="decimal" value={f.principal} onChange={(e) => setF({ ...f, principal: e.target.value })} />
            <Input label={loan ? 'Nº de prestações' : 'Prestações (1)'} type="number" min={1} max={120} value={f.installments}
              onChange={(e) => setF({ ...f, installments: Math.max(1, Math.min(120, Number(e.target.value) || 1)) })} />
            <Input label="Início do desconto" type="date" value={f.start} onChange={(e) => setF({ ...f, start: e.target.value })} />
          </>
        )}
        <Input label="Observações" value={f.notes} onChange={(e) => setF({ ...f, notes: e.target.value })} />
      </FormGrid>
      <FormError error={error} />
    </Modal>
  );
}
