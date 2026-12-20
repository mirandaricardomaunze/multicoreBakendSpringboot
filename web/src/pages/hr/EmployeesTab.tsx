/** Separador Colaboradores do HRPanel (quadro, ficha, perfil, salário, documentos, saúde ocupacional, estado). */
import { useMemo, useState } from 'react';
import toast from 'react-hot-toast';
import { HiOutlineUserPlus } from 'react-icons/hi2';
import { Badge, Button, DataTable, Select, type Column } from '@/components/ui';
import { fmtDate, fmtMoney } from '@/lib/format';
import type { EmployeeDTO } from '@/contracts/generated';
import { EMPLOYEE_STATUS, RowMenu, roleLabel, useEmployees, useIsManagerOrAdmin } from './shared';
import { EmployeeFormModal, EmployeeStatusModal } from './EmployeeForm';
import { DocumentsModal, HealthComplianceModal, HealthModal, ProfileModal, SalaryHistoryModal } from './EmployeeDialogs';

type Dialog = 'form' | 'status' | 'salary' | 'documents' | 'health' | 'profile';

export default function EmployeesTab() {
  const employees = useEmployees();
  const canHealth = useIsManagerOrAdmin();
  const [statusFilter, setStatusFilter] = useState('');
  const [dialog, setDialog] = useState<{ kind: Dialog; employee: EmployeeDTO | null } | null>(null);
  const [complianceOpen, setComplianceOpen] = useState(false);
  const open = (kind: Dialog, employee: EmployeeDTO | null) => setDialog({ kind, employee });
  const close = () => setDialog(null);
  const of = (kind: Dialog) => (dialog?.kind === kind ? dialog.employee : null);

  const rows = useMemo(() => (employees.data ?? []).filter((e) => !statusFilter || e.status?.toUpperCase() === statusFilter), [employees.data, statusFilter]);

  const cols: Column<EmployeeDTO>[] = [
    { key: 'employeeNumber', header: 'Nº' },
    { key: 'name', header: 'Nome' },
    { key: 'email', header: 'Email' },
    { key: 'phone', header: 'Telefone' },
    { key: 'department', header: 'Departamento' },
    { key: 'role', header: 'Cargo', value: (e) => roleLabel(e.role) },
    { key: 'hireDate', header: 'Admissão', render: (e) => fmtDate(e.hireDate) },
    { key: 'status', header: 'Estado', render: (e) => <Badge tone={e.status === 'ACTIVE' ? 'green' : e.status === 'SUSPENDED' ? 'amber' : 'red'}>{EMPLOYEE_STATUS[e.status ?? ''] ?? e.status ?? '—'}</Badge> },
    { key: 'baseSalary', header: 'Salário base', align: 'right', render: (e) => fmtMoney(e.baseSalary) },
    {
      key: 'actions', header: '', align: 'right', sortable: false,
      render: (e) => (
        <RowMenu items={[
          { label: 'Ver perfil', onClick: () => open('profile', e) },
          { label: 'Editar colaborador', onClick: () => open('form', e) },
          { label: 'Evolução salarial', onClick: () => open('salary', e) },
          { label: 'Documentos', onClick: () => open('documents', e) },
          {
            label: 'Saúde ocupacional',
            onClick: () => (canHealth ? open('health', e) : toast.error('Apenas gestores ou administradores podem consultar dados de saúde ocupacional.')),
          },
          { label: 'Alterar estado', onClick: () => open('status', e) },
        ]} />
      ),
    },
  ];

  return (
    <>
      <DataTable columns={cols} rows={rows} loading={employees.isLoading} onRowClick={(e) => open('profile', e)}
        searchPlaceholder="Nome, email, departamento ou cargo…"
        toolbar={<>
          <Select value={statusFilter} onChange={(e) => setStatusFilter(e.target.value)} placeholder="Todos os estados"
            options={Object.entries(EMPLOYEE_STATUS).map(([value, label]) => ({ value, label }))} />
          {canHealth && <Button variant="outline" onClick={() => setComplianceOpen(true)}>Conformidade médica</Button>}
          <Button variant="success" icon={<HiOutlineUserPlus />} onClick={() => open('form', null)}>Novo colaborador</Button>
        </>} />

      <EmployeeFormModal open={dialog?.kind === 'form'} employee={of('form')} onClose={close} />
      <EmployeeStatusModal employee={of('status')} onClose={close} />
      <SalaryHistoryModal employee={of('salary')} onClose={close} />
      <DocumentsModal employee={of('documents')} onClose={close} />
      <HealthModal employee={of('health')} onClose={close} />
      <ProfileModal employee={of('profile')} onClose={close} />
      <HealthComplianceModal open={complianceOpen} onClose={() => setComplianceOpen(false)} />
    </>
  );
}
