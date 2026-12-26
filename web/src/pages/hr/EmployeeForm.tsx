/** HREmployeeFormDialog — ficha do colaborador (dados pessoais, vínculo, acesso e pagamento) e alteração de estado. */
import { useEffect, useRef, useState } from 'react';
import { HiOutlineCamera, HiOutlineTrash } from 'react-icons/hi2';
import { Button, FormGrid, Input, Modal, Select, Tabs } from '@/components/ui';
import { useAction } from '@/hooks/api';
import { hrEmployeesApi } from '@/api/modules/hrEmployees';
import { today } from '@/lib/format';
import type { EmployeeDTO, UpsertEmployeeRequest } from '@/contracts/generated';
import { Avatar, EMPLOYEE_STATUS, FormError, HR, ROLE_OPTIONS, num, scaleImageToBase64 } from './shared';

type Form = Omit<UpsertEmployeeRequest, 'baseSalary'> & { baseSalary: string };

function toForm(e: EmployeeDTO | null): Form {
  return {
    employeeNumber: e?.employeeNumber ?? '', name: e?.name ?? '', email: e?.email ?? '', phone: e?.phone ?? '',
    photo: e?.photo ?? null, taxId: e?.taxId ?? '', inssNumber: e?.inssNumber ?? '', dependentsCount: e?.dependentsCount ?? 0,
    department: e?.department ?? '', role: e?.role ?? 'EMPLOYEE', baseSalary: e?.baseSalary != null ? String(e.baseSalary) : '0',
    hireDate: e?.hireDate ?? today(), contractEndDate: e?.contractEndDate ?? '', username: e?.username ?? '',
    bankName: e?.bankName ?? '', bankAccount: e?.bankAccount ?? '',
  };
}

export function EmployeeFormModal({ open, employee, onClose }: { open: boolean; employee: EmployeeDTO | null; onClose: () => void }) {
  const [f, setF] = useState<Form>(() => toForm(null));
  const [tab, setTab] = useState('personal');
  const [error, setError] = useState<string | null>(null);
  const fileRef = useRef<HTMLInputElement>(null);
  useEffect(() => { if (open) { setF(toForm(employee)); setTab('personal'); setError(null); } }, [open, employee]);

  const save = useAction((req: UpsertEmployeeRequest) => (employee?.id ? hrEmployeesApi.updateEmployee(employee.id, req) : hrEmployeesApi.createEmployee(req)), {
    success: () => (employee ? `Dados do colaborador «${f.name?.trim()}» guardados.` : `Colaborador «${f.name?.trim()}» criado.`),
    invalidate: [[...HR]], onSuccess: onClose,
  });

  const set = <K extends keyof Form>(k: K, v: Form[K]) => setF((p) => ({ ...p, [k]: v }));
  const submit = () => {
    setError(null);
    // Same required fields as UpsertEmployeeRequest: each one says what is missing and opens its tab.
    const missing: Array<[boolean, string, string]> = [
      [!f.employeeNumber?.trim(), 'personal', 'Indique o número interno do colaborador.'],
      [!f.name?.trim(), 'personal', 'O nome completo é obrigatório.'],
      [!f.email?.trim(), 'personal', 'Indique o email do colaborador.'],
      [!!f.email?.trim() && !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(f.email.trim()), 'personal', 'O email do colaborador não é válido.'],
      [!f.department?.trim(), 'job', 'Indique o departamento do colaborador.'],
      [!String(f.baseSalary ?? '').trim(), 'job', 'Indique o salário base.'],
      [!f.hireDate, 'job', 'Indique a data de admissão.'],
    ];
    const first = missing.find(([bad]) => bad);
    if (first) { setTab(first[1]); return setError(first[2]); }
    const t = (s?: string | null) => (s ?? '').trim();
    save.mutate({
      employeeNumber: t(f.employeeNumber), name: t(f.name), email: t(f.email), phone: t(f.phone), photo: f.photo ?? null,
      taxId: t(f.taxId), inssNumber: t(f.inssNumber), dependentsCount: Number(f.dependentsCount) || 0, department: t(f.department),
      role: f.role, baseSalary: num(f.baseSalary), hireDate: f.hireDate || null, contractEndDate: f.contractEndDate || null,
      username: t(f.username), bankName: t(f.bankName), bankAccount: t(f.bankAccount),
    });
  };
  const pickPhoto = async (file?: File) => {
    if (!file) return;
    if (file.size > 2 * 1024 * 1024) return setError('A fotografia excede 2 MB.');
    try { set('photo', await scaleImageToBase64(file, 512)); } catch { setError('Não foi possível ler a fotografia seleccionada.'); }
  };

  return (
    <Modal open={open} onClose={onClose} title={employee ? 'Editar colaborador' : 'Novo colaborador'} size="lg"
      footer={<><Button variant="outline" onClick={onClose}>Cancelar</Button><Button loading={save.isPending} onClick={submit}>Guardar</Button></>}>
      <p className="mb-3 text-sm text-muted">Ficha organizada por dados pessoais, vínculo e pagamento.</p>
      <Tabs active={tab} onChange={setTab} tabs={[{ id: 'personal', label: 'Dados pessoais' }, { id: 'job', label: 'Vínculo' }, { id: 'pay', label: 'Acesso e pagamento' }]} />
      {tab === 'personal' && (
        <div className="space-y-4">
          <div className="flex items-center gap-4">
            <Avatar photo={f.photo} name={f.name || '+'} size={88} />
            <div className="space-y-2">
              <div className="flex gap-2">
                <Button size="sm" variant="outline" icon={<HiOutlineCamera />} onClick={() => fileRef.current?.click()}>Escolher foto</Button>
                <Button size="sm" variant="ghost" icon={<HiOutlineTrash />} disabled={!f.photo} onClick={() => set('photo', null)}>Remover</Button>
              </div>
              <p className="text-xs text-muted">JPG ou PNG · máximo 2 MB</p>
              <input ref={fileRef} type="file" accept="image/png,image/jpeg" className="hidden" onChange={(e) => { pickPhoto(e.target.files?.[0]); e.target.value = ''; }} />
            </div>
          </div>
          <FormGrid>
            <Input label="Número interno" required value={f.employeeNumber ?? ''} onChange={(e) => set('employeeNumber', e.target.value)} />
            <Input label="Nome completo" required value={f.name ?? ''} onChange={(e) => set('name', e.target.value)} />
            <Input label="Email" type="email" required value={f.email ?? ''} onChange={(e) => set('email', e.target.value)} />
            <Input label="Telefone" value={f.phone ?? ''} onChange={(e) => set('phone', e.target.value)} />
            <Input label="NUIT" value={f.taxId ?? ''} onChange={(e) => set('taxId', e.target.value)} />
            <Input label="Nº INSS" value={f.inssNumber ?? ''} onChange={(e) => set('inssNumber', e.target.value)} />
            <Input label="Dependentes IRPS" type="number" min={0} max={20} value={f.dependentsCount} onChange={(e) => set('dependentsCount', Math.max(0, Math.min(20, Number(e.target.value) || 0)))} />
          </FormGrid>
        </div>
      )}
      {tab === 'job' && (
        <FormGrid>
          <Input label="Departamento" required value={f.department ?? ''} onChange={(e) => set('department', e.target.value)} />
          <Select label="Cargo / perfil" value={f.role ?? 'EMPLOYEE'} onChange={(e) => set('role', e.target.value)} options={ROLE_OPTIONS} />
          <Input label="Salário base (MT)" required inputMode="decimal" value={f.baseSalary} onChange={(e) => set('baseSalary', e.target.value)} />
          <Input label="Data de admissão" type="date" required value={f.hireDate ?? ''} onChange={(e) => set('hireDate', e.target.value)} />
          <Input label="Fim do contrato (opcional)" type="date" value={f.contractEndDate ?? ''} onChange={(e) => set('contractEndDate', e.target.value)} />
        </FormGrid>
      )}
      {tab === 'pay' && (
        <FormGrid>
          <Input label="Conta de utilizador (opcional)" value={f.username ?? ''} onChange={(e) => set('username', e.target.value)} />
          <Input label="Banco (opcional)" value={f.bankName ?? ''} onChange={(e) => set('bankName', e.target.value)} />
          <Input label="Conta bancária (opcional)" value={f.bankAccount ?? ''} onChange={(e) => set('bankAccount', e.target.value)} />
        </FormGrid>
      )}
      <FormError error={error} />
    </Modal>
  );
}

export function EmployeeStatusModal({ employee, onClose }: { employee: EmployeeDTO | null; onClose: () => void }) {
  const [status, setStatus] = useState('ACTIVE');
  useEffect(() => { if (employee) setStatus(employee.status?.toUpperCase() ?? 'ACTIVE'); }, [employee]);
  const save = useAction((s: string) => hrEmployeesApi.changeEmployeeStatus(employee!.id!, s), {
    success: 'Estado laboral actualizado.', invalidate: [[...HR]], onSuccess: onClose,
  });
  return (
    <Modal open={!!employee} onClose={onClose} title="Alterar estado laboral" size="sm"
      footer={<><Button variant="outline" onClick={onClose}>Cancelar</Button><Button loading={save.isPending} onClick={() => save.mutate(status)}>Actualizar</Button></>}>
      <p className="mb-3 text-sm text-muted">Actualizar a situação contratual de {employee?.name}.</p>
      <Select label="Novo estado" value={status} onChange={(e) => setStatus(e.target.value)}
        options={Object.entries(EMPLOYEE_STATUS).map(([value, label]) => ({ value, label }))} />
    </Modal>
  );
}
