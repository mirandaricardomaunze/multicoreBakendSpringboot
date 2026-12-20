/** Separador Contratos — HRContractsPanel + HRContractsOperationsCoordinator + HrContractFormDialog. */
import { useEffect, useMemo, useState } from 'react';
import { HiOutlinePlus } from 'react-icons/hi2';
import { Badge, Button, ConfirmDialog, DataTable, FormGrid, Input, Modal, Select, type Column } from '@/components/ui';
import { useAction, useApi } from '@/hooks/api';
import { hrContractsApi } from '@/api/modules/hrContracts';
import { fmtDate, fmtMoney, today } from '@/lib/format';
import type { CreateContractRequest, EmploymentContractDTO, RenewContractRequest } from '@/contracts/generated';
import { FormError, HR, K, RowMenu, blank, num, useEmployees, useSensitivePrint } from './shared';

const TYPES = [
  { value: 'SEM_TERMO', label: 'Sem termo' }, { value: 'TERMO_CERTO', label: 'A termo certo' }, { value: 'TERMO_INCERTO', label: 'A termo incerto' },
  { value: 'TEMPORARIO', label: 'Temporário' }, { value: 'ESTAGIO', label: 'Estágio' },
];
const statusText = (c: EmploymentContractDTO) => (c.expired ? 'Prazo terminado' : c.statusLabel ?? c.status ?? '—');
const statusTone = (c: EmploymentContractDTO) => (c.expired ? 'red' : c.status === 'ACTIVE' ? 'green' : c.status === 'DRAFT' ? 'amber' : 'slate');

export default function ContractsTab() {
  const contracts = useApi([...K.contracts], hrContractsApi.getAllContracts);
  const alerts = useApi(['hr', 'contracts', 'alerts'], hrContractsApi.getContractAlerts);
  const [statusFilter, setStatusFilter] = useState('');
  const [createOpen, setCreateOpen] = useState(false);
  const [activating, setActivating] = useState<EmploymentContractDTO | null>(null);
  const [renewing, setRenewing] = useState<EmploymentContractDTO | null>(null);
  const [terminating, setTerminating] = useState<EmploymentContractDTO | null>(null);
  const printer = useSensitivePrint();

  const activate = useAction((c: EmploymentContractDTO) => hrContractsApi.activateContract(c.id!), {
    success: 'Contrato activado.', invalidate: [[...HR]], onSuccess: () => setActivating(null),
  });
  const rows = useMemo(() => (contracts.data ?? []).filter((c) => !statusFilter || statusText(c) === statusFilter), [contracts.data, statusFilter]);
  const statuses = useMemo(() => [...new Set((contracts.data ?? []).map(statusText))], [contracts.data]);
  const ending = alerts.data?.endingSoon?.length ?? 0, probation = alerts.data?.probationEndingSoon?.length ?? 0;

  const print = (c: EmploymentContractDTO) => printer.print('EMPLOYMENT_CONTRACT', c.id!, `Contrato ${c.contractNumber ?? ''}`, () => hrContractsApi.renderContract(c.id!));

  const cols: Column<EmploymentContractDTO>[] = [
    { key: 'contractNumber', header: 'Nº' },
    { key: 'employeeName', header: 'Colaborador' },
    { key: 'contractTypeLabel', header: 'Tipo' },
    { key: 'jobTitle', header: 'Função' },
    { key: 'startDate', header: 'Início', render: (c) => fmtDate(c.startDate) },
    { key: 'endDate', header: 'Fim', render: (c) => (c.endDate ? fmtDate(c.endDate) : 'Sem termo') },
    { key: 'agreedSalary', header: 'Salário', align: 'right', render: (c) => fmtMoney(c.agreedSalary) },
    { key: 'status', header: 'Estado', value: statusText, render: (c) => <Badge tone={statusTone(c)}>{statusText(c)}</Badge> },
    {
      key: 'actions', header: '', align: 'right', sortable: false, render: (c) => (
        <RowMenu items={[
          { label: 'Imprimir PDF', onClick: () => print(c) },
          { label: 'Activar', onClick: () => setActivating(c) },
          { label: 'Renovar', onClick: () => setRenewing(c) },
          { label: 'Cessar', danger: true, onClick: () => setTerminating(c) },
        ]} />
      ),
    },
  ];

  return (
    <>
      {(ending > 0 || probation > 0) && (
        <div className="mb-3 rounded-lg border border-amber-200 bg-amber-50 px-4 py-2 text-sm text-amber-800 dark:border-amber-900 dark:bg-amber-950/30 dark:text-amber-200">
          {ending > 0 && <div>{ending} contrato(s) a terminar em breve: {alerts.data?.endingSoon?.map((c) => `${c.employeeName} (${fmtDate(c.endDate)})`).join(', ')}</div>}
          {probation > 0 && <div>{probation} período(s) experimental(is) a terminar: {alerts.data?.probationEndingSoon?.map((c) => `${c.employeeName} (${fmtDate(c.probationEndDate)})`).join(', ')}</div>}
        </div>
      )}
      <DataTable columns={cols} rows={rows} loading={contracts.isLoading} searchPlaceholder="Nº, colaborador ou função…"
        toolbar={<>
          <Select value={statusFilter} onChange={(e) => setStatusFilter(e.target.value)} placeholder="Todos os estados" options={statuses.map((s) => ({ value: s, label: s }))} />
          <Button variant="success" icon={<HiOutlinePlus />} onClick={() => setCreateOpen(true)}>Novo contrato</Button>
        </>} />
      {printer.dialog}
      <CreateContractModal open={createOpen} onClose={() => setCreateOpen(false)} />
      <RenewContractModal contract={renewing} onClose={() => setRenewing(null)} />
      <TerminateContractModal contract={terminating} onClose={() => setTerminating(null)} />
      <ConfirmDialog open={!!activating} onClose={() => setActivating(null)} loading={activate.isPending} tone="success" title="Activar contrato" confirmLabel="Activar"
        message={`Pôr o contrato ${activating?.contractNumber ?? ''} a vigorar? O salário acordado passa a ser o da ficha do colaborador.`}
        onConfirm={() => activating && activate.mutate(activating)} />
    </>
  );
}

function CreateContractModal({ open, onClose }: { open: boolean; onClose: () => void }) {
  const employees = useEmployees();
  const blankForm = () => ({ employeeId: '', type: 'SEM_TERMO', job: '', start: today(), end: '', probation: '', salary: '0', hours: 40, location: '', reason: '' });
  const [f, setF] = useState(blankForm);
  const [error, setError] = useState<string | null>(null);
  useEffect(() => { if (open) { setF(blankForm()); setError(null); } }, [open]);
  const emp = (employees.data ?? []).find((e) => String(e.id) === f.employeeId);
  const save = useAction((req: CreateContractRequest) => hrContractsApi.createContract(req), {
    success: () => `Contrato de ${emp?.name ?? ''} criado em rascunho; use Activar para o pôr a vigorar.`, invalidate: [[...HR]], onSuccess: onClose,
  });
  const submit = () => {
    setError(null);
    if (!f.employeeId) return setError('Seleccione o colaborador.');
    if (!f.start) return setError('Indique a data de início.');
    save.mutate({
      employeeId: Number(f.employeeId), contractType: f.type, startDate: f.start, endDate: f.end || null, probationEndDate: f.probation || null,
      agreedSalary: num(f.salary), weeklyHours: f.hours, jobTitle: f.job.trim(), workLocation: f.location.trim(), termReason: f.reason.trim(),
    });
  };
  const set = (k: keyof ReturnType<typeof blankForm>) => (e: { target: { value: string } }) => setF({ ...f, [k]: e.target.value });
  return (
    <Modal open={open} onClose={onClose} title="Novo contrato" size="lg"
      footer={<><Button variant="outline" onClick={onClose}>Cancelar</Button><Button loading={save.isPending} onClick={submit}>Guardar</Button></>}>
      <p className="mb-3 text-sm text-muted">Condições acordadas.</p>
      {(employees.data?.length ?? 0) === 0 && !employees.isLoading ? <p className="text-sm text-amber-600">Registe primeiro um colaborador.</p> : (
        <FormGrid>
          <Select label="Colaborador" required value={f.employeeId} onChange={set('employeeId')} placeholder="Seleccione…"
            options={(employees.data ?? []).map((e) => ({ value: e.id!, label: `${e.name ?? ''} (${e.employeeNumber ?? ''})` }))} />
          <Select label="Tipo de contrato" value={f.type} onChange={set('type')} options={TYPES} />
          <Input label="Função" value={f.job} onChange={set('job')} />
          <Input label="Local de trabalho" value={f.location} onChange={set('location')} />
          <Input label="Início" type="date" required value={f.start} onChange={set('start')} />
          <Input label="Fim (opcional)" type="date" value={f.end} onChange={set('end')} />
          <Input label="Fim da experiência (opcional)" type="date" value={f.probation} onChange={set('probation')} />
          <Input label="Salário acordado (MT)" inputMode="decimal" value={f.salary} onChange={set('salary')} />
          <Input label="Horas semanais" type="number" min={1} max={80} value={f.hours} onChange={(e) => setF({ ...f, hours: Math.max(1, Math.min(80, Number(e.target.value) || 40)) })} />
          <Input label="Motivo do termo (obrigatório a termo)" value={f.reason} onChange={set('reason')} />
        </FormGrid>
      )}
      <FormError error={error} />
    </Modal>
  );
}

function plusOne(d: string) {
  const x = new Date(`${d}T00:00:00`); x.setDate(x.getDate() + 1);
  return `${x.getFullYear()}-${String(x.getMonth() + 1).padStart(2, '0')}-${String(x.getDate()).padStart(2, '0')}`;
}

function RenewContractModal({ contract, onClose }: { contract: EmploymentContractDTO | null; onClose: () => void }) {
  const [start, setStart] = useState(today());
  const [end, setEnd] = useState('');
  const [salary, setSalary] = useState('0');
  useEffect(() => {
    if (!contract) return;
    setStart(contract.endDate ? plusOne(contract.endDate) : today()); setEnd(''); setSalary(String(contract.agreedSalary ?? 0));
  }, [contract]);
  const save = useAction((req: RenewContractRequest) => hrContractsApi.renewContract(contract!.id!, req), {
    success: 'Contrato renovado.', invalidate: [[...HR]], onSuccess: onClose,
  });
  return (
    <Modal open={!!contract} onClose={onClose} title={`Renovar ${contract?.contractNumber ?? ''}`} size="sm"
      footer={<><Button variant="outline" onClick={onClose}>Cancelar</Button>
        <Button loading={save.isPending} onClick={() => save.mutate({ startDate: start || null, endDate: end || null, agreedSalary: num(salary), termReason: null })}>Renovar</Button></>}>
      <p className="mb-3 text-sm text-muted">O contrato anterior fecha na véspera do novo.</p>
      <div className="form-flow">
        <Input label="Novo início" type="date" value={start} onChange={(e) => setStart(e.target.value)} />
        <Input label="Novo fim (opcional)" type="date" value={end} onChange={(e) => setEnd(e.target.value)} />
        <Input label="Salário acordado (MT)" inputMode="decimal" value={salary} onChange={(e) => setSalary(e.target.value)} />
      </div>
    </Modal>
  );
}

function TerminateContractModal({ contract, onClose }: { contract: EmploymentContractDTO | null; onClose: () => void }) {
  const [date, setDate] = useState(today());
  const [reason, setReason] = useState('');
  useEffect(() => { if (contract) { setDate(today()); setReason(''); } }, [contract]);
  const save = useAction(() => hrContractsApi.terminateContract(contract!.id!, date || null, reason.trim()), {
    success: 'Contrato cessado.', invalidate: [[...HR]], onSuccess: onClose,
  });
  return (
    <Modal open={!!contract} onClose={onClose} title={`Cessar ${contract?.contractNumber ?? ''}`} size="sm"
      footer={<><Button variant="outline" onClick={onClose}>Cancelar</Button><Button variant="danger" disabled={!blank(reason)} loading={save.isPending} onClick={() => save.mutate()}>Cessar</Button></>}>
      <p className="mb-3 text-sm text-muted">A cessação fica auditada.</p>
      <div className="form-flow">
        <Input label="Data da cessação" type="date" value={date} onChange={(e) => setDate(e.target.value)} />
        <Input label="Motivo (obrigatório)" required value={reason} onChange={(e) => setReason(e.target.value)} />
      </div>
    </Modal>
  );
}
