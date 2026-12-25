/** Separador Despesas — HRExpensesPanel + HrExpensesViewCoordinator + HrExpenseClaimDialog (com centro de custo). */
import { useEffect, useMemo, useState } from 'react';
import { HiOutlinePaperAirplane, HiOutlineArrowDownTray } from 'react-icons/hi2';
import { Button, DataTable, FormGrid, Input, Modal, Select, StatusBadge, type Column } from '@/components/ui';
import { useAction, useApi } from '@/hooks/api';
import { hrExpensesApi } from '@/api/modules/hrExpenses';
import { hrSupportApi } from '@/api/modules/hrSupport';
import { fmtDateTime, fmtMoney } from '@/lib/format';
import type { CreateExpenseClaimRequest, ExpenseClaimDTO } from '@/contracts/generated';
import { EmployeeSelect, FormError, HR, K, exportCsv, num, useEmployees } from './shared';

const CATEGORIES = [
  { value: 'MEALS', label: 'Alimentação' }, { value: 'TRAVEL', label: 'Deslocações' },
  { value: 'LODGING', label: 'Alojamento' }, { value: 'OTHER', label: 'Outros' },
];
const categoryLabel = (c?: string | null) => CATEGORIES.find((x) => x.value === c)?.label ?? c ?? '—';

export default function ExpensesTab() {
  const expenses = useApi([...K.expenses], hrExpensesApi.getAllExpenses);
  const [status, setStatus] = useState('');
  const [open, setOpen] = useState(false);
  const rows = useMemo(() => (expenses.data ?? []).filter((c) => !status || c.status === status), [expenses.data, status]);
  const cols: Column<ExpenseClaimDTO>[] = [
    { key: 'createdAt', header: 'Data', render: (c) => fmtDateTime(c.createdAt) },
    { key: 'employeeName', header: 'Colaborador' },
    { key: 'amount', header: 'Valor', align: 'right', render: (c) => fmtMoney(c.amount) },
    { key: 'category', header: 'Categoria', wideOnly: true, value: (c) => categoryLabel(c.category) },
    { key: 'description', header: 'Descrição', wideOnly: true },
    { key: 'status', header: 'Estado', render: (c) => <StatusBadge status={c.status} /> },
    { key: 'rejectionReason', header: 'Motivo rejeição' },
  ];
  const exportList = () => exportCsv('despesas.csv', ['Colaborador', 'Valor', 'Categoria', 'Estado', 'Motivo Rejeição'],
    rows.map((c) => [c.employeeName, c.amount, categoryLabel(c.category), c.status, c.rejectionReason]));
  return (
    <>
      <DataTable columns={cols} rows={rows} loading={expenses.isLoading} searchPlaceholder="Colaborador, categoria ou motivo…"
        toolbar={<>
          <Select value={status} onChange={(e) => setStatus(e.target.value)} placeholder="Todos os estados"
            options={[{ value: 'PENDING_APPROVAL', label: 'Pendente de aprovação' }, { value: 'APPROVED', label: 'Aprovado' }, { value: 'REJECTED', label: 'Rejeitado' }]} />
          <Button variant="outline" icon={<HiOutlineArrowDownTray />} onClick={exportList}>Exportar</Button>
          <Button variant="success" icon={<HiOutlinePaperAirplane />} onClick={() => setOpen(true)}>Submeter despesa</Button>
        </>} />
      <p className="mt-2 text-xs text-muted">A aprovação ou rejeição das notas de despesa faz-se na caixa de aprovações.</p>
      <ExpenseClaimModal open={open} onClose={() => setOpen(false)} />
    </>
  );
}

function ExpenseClaimModal({ open, onClose }: { open: boolean; onClose: () => void }) {
  const employees = useEmployees();
  const centers = useApi(['hr', 'cost-centers'], hrSupportApi.listCostCenters, { enabled: open, retry: false });
  const [employeeId, setEmployeeId] = useState<number | ''>('');
  const [category, setCategory] = useState('MEALS');
  const [amount, setAmount] = useState('');
  const [desc, setDesc] = useState('');
  const [center, setCenter] = useState('');
  const [error, setError] = useState<string | null>(null);
  useEffect(() => { if (open) { setEmployeeId(''); setCategory('MEALS'); setAmount(''); setDesc(''); setCenter(''); setError(null); } }, [open]);
  const emp = (employees.data ?? []).find((e) => e.id === employeeId);
  const save = useAction((req: CreateExpenseClaimRequest) => hrExpensesApi.submitExpense(req), {
    success: () => `Despesa de ${fmtMoney(num(amount))} de ${emp?.name ?? ''} submetida.`, invalidate: [[...HR]], onSuccess: onClose,
  });
  const submit = () => {
    setError(null);
    if (!employeeId) return setError('Seleccione o colaborador.');
    if (!(num(amount) > 0)) return setError('Indique um valor positivo.');
    if (!desc.trim()) return setError('Indique uma descrição.');
    save.mutate({ employeeId, amount: num(amount), category, description: desc.trim(), costCenterId: center ? Number(center) : null });
  };
  return (
    <Modal open={open} onClose={onClose} title="Submeter despesa"
      footer={<><Button variant="outline" onClick={onClose}>Cancelar</Button><Button loading={save.isPending} onClick={submit}>Submeter</Button></>}>
      <p className="mb-3 text-sm text-muted">Nota de despesa do colaborador.</p>
      <FormGrid>
        <EmployeeSelect employees={employees.data ?? []} value={employeeId} onChange={setEmployeeId} />
        <Select label="Categoria" value={category} onChange={(e) => setCategory(e.target.value)} options={CATEGORIES} />
        <Input label="Valor (MT)" inputMode="decimal" value={amount} onChange={(e) => setAmount(e.target.value)} />
        <Select label="Centro de custo" value={center} onChange={(e) => setCenter(e.target.value)} placeholder="Centro por omissão"
          options={(centers.data ?? []).filter((c) => c.active).map((c) => ({ value: c.id!, label: `${c.code ?? ''} — ${c.name ?? ''}` }))} />
        <Input label="Descrição" value={desc} onChange={(e) => setDesc(e.target.value)} containerClassName="field-full" />
      </FormGrid>
      <FormError error={error} />
    </Modal>
  );
}
