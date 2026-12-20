/** HREmployeeSalaryDialog, HREmployeeDocumentsDialog, HREmployeeOccupationalHealthDialog e HREmployeeProfileDialog. */
import { useEffect, useRef, useState } from 'react';
import toast from 'react-hot-toast';
import { HiOutlinePlus, HiOutlinePaperClip, HiOutlineBanknotes, HiOutlineShieldCheck, HiOutlineTrash } from 'react-icons/hi2';
import {
  Badge, Button, ConfirmDialog, DataTable, DetailList, FormGrid, Input, Loading, Modal, Select, Tabs, type Column, ActionMenu } from '@/components/ui';
import { useAction, useApi } from '@/hooks/api';
import { errorText } from '@/api/http';
import { hrEmployeesApi } from '@/api/modules/hrEmployees';
import { hrExpensesApi } from '@/api/modules/hrExpenses';
import { hrPayrollApi } from '@/api/modules/hrPayroll';
import { hrTimeSheetApi } from '@/api/modules/hrTimeSheet';
import { fmtDate, fmtMoney, today } from '@/lib/format';
import { StatusBadge } from '@/components/ui';
import type {
  CreateSalaryChangeRequest, EmployeeDTO, EmployeeDocumentDTO, OccupationalHealthExamDTO, SaveEmployeeDocumentRequest,
  SaveOccupationalHealthExamRequest,
} from '@/contracts/generated';
import {
  Avatar, BarChart, EMPLOYEE_STATUS, FormError, HR, K, absenceLabel, base64ToBlob, blank, days, fileToBase64, fitnessLabel,
  healthSituation, num, period, plural, roleLabel,
} from './shared';

/* ───────── Evolução salarial ───────── */
const SALARY_REASONS = [
  { value: 'AUMENTO', label: 'Aumento' }, { value: 'PROMOCAO', label: 'Promoção' }, { value: 'REVISAO_ANUAL', label: 'Revisão anual' },
  { value: 'ACORDO', label: 'Acordo' }, { value: 'CORRECCAO', label: 'Correcção' },
];

export function SalaryHistoryModal({ employee, onClose }: { employee: EmployeeDTO | null; onClose: () => void }) {
  const id = employee?.id;
  const history = useApi(['hr', 'salary-history', id], () => hrExpensesApi.getSalaryHistory(id!), { enabled: id != null });
  const [changeOpen, setChangeOpen] = useState(false);
  const rows = history.data ?? [];
  const chart = [...rows].reverse().map((c) => ({ label: fmtDate(c.effectiveDate), value: c.newSalary ?? 0 }));
  return (
    <>
      <Modal open={!!employee && !changeOpen} onClose={onClose} title={`Evolução salarial — ${employee?.name ?? ''}`} size="lg"
        footer={<><Button variant="outline" onClick={onClose}>Fechar</Button><Button icon={<HiOutlinePlus />} onClick={() => setChangeOpen(true)}>Registar alteração</Button></>}>
        <p className="mb-3 text-sm text-muted">Série cronológica de alterações e revisões de salário base.</p>
        <div className="space-y-4">
          <BarChart title="Evolução do salário base" data={chart} format={(v) => fmtMoney(v)} />
          <DataTable search={false} loading={history.isLoading} rows={rows} columns={[
            { key: 'effectiveDate', header: 'Data de efeito', render: (c) => fmtDate(c.effectiveDate) },
            { key: 'previousSalary', header: 'Anterior', align: 'right', render: (c) => fmtMoney(c.previousSalary) },
            { key: 'newSalary', header: 'Novo', align: 'right', render: (c) => fmtMoney(c.newSalary) },
            { key: 'difference', header: 'Diferença', align: 'right', render: (c) => fmtMoney(c.difference) },
            { key: 'reasonLabel', header: 'Motivo' },
            { key: 'jobTitle', header: 'Função' },
            { key: 'approvedBy', header: 'Aprovado por' },
          ]} />
        </div>
      </Modal>
      <SalaryChangeModal employee={changeOpen ? employee : null} onClose={() => setChangeOpen(false)} />
    </>
  );
}

function SalaryChangeModal({ employee, onClose }: { employee: EmployeeDTO | null; onClose: () => void }) {
  const [salary, setSalary] = useState('');
  const [date, setDate] = useState(today());
  const [reason, setReason] = useState('AUMENTO');
  const [job, setJob] = useState('');
  const [notes, setNotes] = useState('');
  useEffect(() => {
    if (!employee) return;
    setSalary(String(employee.baseSalary ?? '0')); setDate(today()); setReason('AUMENTO'); setJob(''); setNotes('');
  }, [employee]);
  const save = useAction((req: CreateSalaryChangeRequest) => hrExpensesApi.registerSalaryChange(req), {
    success: `Alteração salarial de ${employee?.name ?? ''} registada.`, invalidate: [[...HR]], onSuccess: onClose,
  });
  return (
    <Modal open={!!employee} onClose={onClose} title={`Alteração salarial — ${employee?.name ?? ''}`}
      footer={<><Button variant="outline" onClick={onClose}>Cancelar</Button>
        <Button loading={save.isPending} onClick={() => save.mutate({
          employeeId: employee!.id, newSalary: num(salary), effectiveDate: date || null, reason, jobTitle: blank(job), department: null, notes: blank(notes),
        })}>Guardar</Button></>}>
      <p className="mb-3 text-sm text-muted">Uma data de efeito futura é um compromisso: não mexe na ficha até lá chegar, mas já manda no recibo desse mês.</p>
      <FormGrid>
        <Input label="Novo salário (MT)" inputMode="decimal" value={salary} onChange={(e) => setSalary(e.target.value)} />
        <Input label="Data de efeito" type="date" value={date} onChange={(e) => setDate(e.target.value)} />
        <Select label="Motivo" value={reason} onChange={(e) => setReason(e.target.value)} options={SALARY_REASONS} />
        <Input label="Nova função (vazio = mantém)" value={job} onChange={(e) => setJob(e.target.value)} />
        <Input label="Observações" value={notes} onChange={(e) => setNotes(e.target.value)} containerClassName="field-full" />
      </FormGrid>
    </Modal>
  );
}

/* ───────── Documentos ───────── */
const DOCUMENT_TYPES = ['BI', 'DIRE', 'PASSAPORTE', 'NUIT', 'CERTIFICADO', 'OUTRO'];
export function documentSituation(d: EmployeeDocumentDTO) {
  if (!d.expiryDate) return 'Sem validade';
  if (d.expired) return `Caducado há ${days(d.daysUntilExpiry)}`;
  return `Válido — faltam ${days(d.daysUntilExpiry)}`;
}

export function DocumentsModal({ employee, onClose }: { employee: EmployeeDTO | null; onClose: () => void }) {
  const id = employee?.id;
  const docs = useApi(['hr', 'documents', id], () => hrEmployeesApi.getEmployeeDocuments(id!), { enabled: id != null });
  const [newOpen, setNewOpen] = useState(false);
  const [removing, setRemoving] = useState<EmployeeDocumentDTO | null>(null);
  const del = useAction((d: EmployeeDocumentDTO) => hrEmployeesApi.deleteEmployeeDocument(d.id!), {
    success: 'Documento eliminado.', invalidate: [['hr', 'documents']], onSuccess: () => setRemoving(null),
  });
  return (
    <>
      <Modal open={!!employee && !newOpen} onClose={onClose} title={`Documentos — ${employee?.name ?? ''}`} size="lg"
        footer={<><Button variant="outline" onClick={onClose}>Fechar</Button><Button icon={<HiOutlinePlus />} onClick={() => setNewOpen(true)}>Novo documento</Button></>}>
        <p className="mb-3 text-sm text-muted">Documentos oficiais com monitorização de validade e alertas de caducidade.</p>
        <DataTable search={false} loading={docs.isLoading} rows={docs.data} columns={[
          { key: 'documentType', header: 'Tipo' },
          { key: 'documentNumber', header: 'Número' },
          { key: 'issueDate', header: 'Emissão', render: (d) => fmtDate(d.issueDate) },
          { key: 'expiryDate', header: 'Validade', render: (d) => (d.expiryDate ? fmtDate(d.expiryDate) : 'Não caduca') },
          { key: 'situation', header: 'Situação', value: documentSituation, render: (d) => <Badge tone={d.expired ? 'red' : d.expiryDate ? 'green' : 'slate'}>{documentSituation(d)}</Badge> },
          { key: 'actions', header: '', align: 'right', sortable: false, render: (d) => <Button size="xs" variant="ghost" icon={<HiOutlineTrash />} onClick={() => setRemoving(d)} aria-label="Eliminar" /> },
        ]} />
      </Modal>
      <DocumentFormModal employee={newOpen ? employee : null} onClose={() => setNewOpen(false)} />
      <ConfirmDialog open={!!removing} onClose={() => setRemoving(null)} loading={del.isPending} title="Eliminar documento"
        message={`Eliminar o documento ${removing?.documentType ?? ''} ${removing?.documentNumber ?? ''}?`} confirmLabel="Eliminar"
        onConfirm={() => removing && del.mutate(removing)} />
    </>
  );
}

function DocumentFormModal({ employee, onClose }: { employee: EmployeeDTO | null; onClose: () => void }) {
  const [f, setF] = useState({ type: 'BI', number: '', issue: '', expiry: '', notes: '' });
  useEffect(() => { if (employee) setF({ type: 'BI', number: '', issue: '', expiry: '', notes: '' }); }, [employee]);
  const save = useAction((req: SaveEmployeeDocumentRequest) => hrEmployeesApi.saveEmployeeDocument(req), {
    success: () => `Documento ${f.type} de ${employee?.name ?? ''} registado.`, invalidate: [['hr', 'documents']], onSuccess: onClose,
  });
  return (
    <Modal open={!!employee} onClose={onClose} title={`Novo documento — ${employee?.name ?? ''}`}
      footer={<><Button variant="outline" onClick={onClose}>Cancelar</Button>
        <Button loading={save.isPending} onClick={() => save.mutate({
          employeeId: employee!.id, documentType: f.type, documentNumber: blank(f.number), issueDate: f.issue || null, expiryDate: f.expiry || null, notes: blank(f.notes),
        })}>Guardar</Button></>}>
      <p className="mb-3 text-sm text-muted">Deixar a validade vazia significa que o documento não caduca — não é o mesmo que ainda não a saber.</p>
      <FormGrid>
        <Select label="Tipo" value={f.type} onChange={(e) => setF({ ...f, type: e.target.value })} options={DOCUMENT_TYPES.map((t) => ({ value: t, label: t }))} />
        <Input label="Número" value={f.number} onChange={(e) => setF({ ...f, number: e.target.value })} />
        <Input label="Emissão" type="date" value={f.issue} onChange={(e) => setF({ ...f, issue: e.target.value })} />
        <Input label="Validade (vazio = não caduca)" type="date" value={f.expiry} onChange={(e) => setF({ ...f, expiry: e.target.value })} />
        <Input label="Observações" value={f.notes} onChange={(e) => setF({ ...f, notes: e.target.value })} containerClassName="field-full" />
      </FormGrid>
    </Modal>
  );
}

/* ───────── Saúde ocupacional ───────── */
const FITNESS = [{ value: 'FIT', label: 'Apto' }, { value: 'FIT_WITH_RESTRICTIONS', label: 'Apto com restrições' }, { value: 'UNFIT', label: 'Inapto' }];

export function HealthModal({ employee, onClose }: { employee: EmployeeDTO | null; onClose: () => void }) {
  const id = employee?.id;
  const history = useApi(['hr', 'health', id], () => hrEmployeesApi.getOccupationalHealthHistory(id!), { enabled: id != null });
  const [selected, setSelected] = useState<OccupationalHealthExamDTO | null>(null);
  const [formOpen, setFormOpen] = useState(false);
  const [paying, setPaying] = useState<OccupationalHealthExamDTO | null>(null);
  const [complianceOpen, setComplianceOpen] = useState(false);
  useEffect(() => setSelected(null), [employee]);

  const pay = useAction((e: OccupationalHealthExamDTO) => hrEmployeesApi.payOccupationalHealthExam(e.id!), {
    success: (r) => `Pagamento de ${fmtMoney(r?.cost)} do exame registado.`, invalidate: [['hr', 'health']], onSuccess: () => setPaying(null),
  });
  const rows = history.data ?? [];
  const spent = rows.reduce((s, e) => s + (e.cost ?? 0), 0);
  const owed = rows.filter((e) => !e.paid).reduce((s, e) => s + (e.cost ?? 0), 0);

  const openAttachment = async () => {
    if (!selected) return toast.error('Escolha na lista o exame cujo comprovativo quer abrir.');
    if (!selected.hasAttachment) return toast('Este exame não tem comprovativo digitalizado.');
    try {
      const a = await hrEmployeesApi.getOccupationalHealthAttachment(selected.id!);
      const name = a.fileName ?? 'comprovativo.pdf';
      const type = /\.pdf$/i.test(name) ? 'application/pdf' : /\.png$/i.test(name) ? 'image/png' : 'image/jpeg';
      const url = URL.createObjectURL(base64ToBlob(a.content ?? '', type));
      window.open(url, '_blank');
      setTimeout(() => URL.revokeObjectURL(url), 60_000);
    } catch (e) { toast.error(errorText(e)); }
  };
  const askPay = () => {
    if (!selected) return toast.error('Escolha na lista o exame cuja fatura vai pagar.');
    if (selected.cost == null) return toast.error('Registe a fatura da clínica antes de pagar este exame.');
    if (selected.paid) return toast(`Este exame foi pago em ${fmtDate(selected.paidAt)}.`);
    setPaying(selected);
  };

  const cols: Column<OccupationalHealthExamDTO>[] = [
    { key: 'examDate', header: 'Exame', render: (e) => fmtDate(e.examDate) },
    { key: 'expiryDate', header: 'Validade', render: (e) => fmtDate(e.expiryDate) },
    { key: 'fitnessResult', header: 'Resultado', value: (e) => fitnessLabel(e.fitnessResult) },
    { key: 'validityStatus', header: 'Situação', render: (e) => <Badge tone={e.validityStatus === 'EXPIRED' ? 'red' : e.validityStatus === 'EXPIRING' ? 'amber' : 'green'}>{healthSituation(e.validityStatus, e.daysUntilExpiry)}</Badge> },
    { key: 'providerName', header: 'Prestador' },
    { key: 'cost', header: 'Custo', align: 'right', render: (e) => (e.cost == null ? '—' : fmtMoney(e.cost)) },
    { key: 'paid', header: 'Pagamento', render: (e) => (e.cost == null ? '—' : e.paid ? `Pago em ${fmtDate(e.paidAt)}` : 'Por pagar') },
    { key: 'hasAttachment', header: 'Comprovativo', render: (e) => (e.hasAttachment ? 'Sim' : 'Não') },
  ];

  return (
    <>
      <Modal open={!!employee && !formOpen && !complianceOpen && !paying} onClose={onClose} title={`Saúde ocupacional — ${employee?.name ?? ''}`} size="xl"
        footer={<Button variant="outline" onClick={onClose}>Fechar</Button>}>
        <div className="space-y-3">
          <p className="text-sm text-muted">
            Dados clínicos restritos · cada consulta fica registada na auditoria · cada renovação mantém o histórico anterior.<br />
            {spent === 0 ? 'Sem custos de exames registados para este trabalhador.' : <>Custo suportado pela empresa: <b>{fmtMoney(spent)}</b> · por pagar às clínicas: <b>{fmtMoney(owed)}</b></>}
          </p>
          <div className="flex flex-wrap gap-2">
            <Button size="sm" icon={<HiOutlinePlus />} onClick={() => setFormOpen(true)}>{rows.length ? 'Registar renovação' : 'Registar exame'}</Button>
            <ActionMenu label="Mais">
              <Button size="sm" variant="outline" icon={<HiOutlinePaperClip />} onClick={openAttachment}>Abrir comprovativo</Button>
              <Button size="sm" variant="outline" icon={<HiOutlineBanknotes />} onClick={askPay}>Pagar exame</Button>
              <Button size="sm" variant="outline" icon={<HiOutlineShieldCheck />} onClick={() => setComplianceOpen(true)}>Conformidade e custos</Button>
            </ActionMenu>
          </div>
          <DataTable search={false} loading={history.isLoading} rows={rows} columns={cols} onRowClick={setSelected} selectedKey={selected?.id ?? null} />
        </div>
      </Modal>
      <HealthExamFormModal employee={formOpen ? employee : null} onClose={() => setFormOpen(false)} />
      <HealthComplianceModal open={complianceOpen} onClose={() => setComplianceOpen(false)} />
      <ConfirmDialog open={!!paying} onClose={() => setPaying(null)} loading={pay.isPending} tone="primary" title="Confirmar pagamento" confirmLabel="Pagar"
        message={`Pagar ${fmtMoney(paying?.cost)} a ${paying?.providerName ?? 'prestador não identificado'} pelo exame de ${employee?.name ?? ''}? A saída sai da tesouraria como encargo da empresa.`}
        onConfirm={() => paying && pay.mutate(paying)} />
    </>
  );
}

function HealthExamFormModal({ employee, onClose }: { employee: EmployeeDTO | null; onClose: () => void }) {
  const providers = useApi(['hr', 'health-providers'], hrEmployeesApi.getHealthProviders, { enabled: !!employee });
  const blankForm = () => {
    const next = new Date(); next.setFullYear(next.getFullYear() + 1);
    return { card: '', examDate: today(), expiry: next.toISOString().slice(0, 10), result: 'FIT', provider: '', clinic: '', doctor: '', restrictions: '', notes: '', cost: '', invoice: '' };
  };
  const [f, setF] = useState(blankForm);
  const [file, setFile] = useState<File | null>(null);
  const [error, setError] = useState<string | null>(null);
  const fileRef = useRef<HTMLInputElement>(null);
  useEffect(() => { if (employee) { setF(blankForm()); setFile(null); setError(null); } }, [employee]);

  const save = useAction((req: SaveOccupationalHealthExamRequest) => hrEmployeesApi.registerOccupationalHealthExam(req), {
    success: `Exame ocupacional de ${employee?.name ?? ''} registado.`, invalidate: [['hr', 'health']], onSuccess: onClose,
  });
  const submit = async () => {
    setError(null);
    let cost: number | null = null;
    if (f.cost.trim()) { cost = Number(f.cost.trim().replace(',', '.')); if (!Number.isFinite(cost)) return setError('Introduza um custo válido para o exame.'); }
    let attachmentData: string | null = null;
    if (file) {
      if (file.size > 5_000_000) return setError('O ficheiro excede 5 MB.');
      attachmentData = await fileToBase64(file);
    }
    save.mutate({
      employeeId: employee!.id, cardNumber: blank(f.card), examDate: f.examDate || null, expiryDate: f.expiry || null, fitnessResult: f.result,
      providerId: f.provider ? Number(f.provider) : null, clinic: blank(f.clinic), doctorName: blank(f.doctor), restrictions: blank(f.restrictions),
      notes: blank(f.notes), cost, invoiceNumber: blank(f.invoice), attachmentName: file?.name ?? null, attachmentData,
    });
  };
  const set = (k: keyof ReturnType<typeof blankForm>) => (e: { target: { value: string } }) => setF({ ...f, [k]: e.target.value });
  return (
    <Modal open={!!employee} onClose={onClose} title={`Exame de saúde — ${employee?.name ?? ''}`} size="lg"
      footer={<><Button variant="outline" onClick={onClose}>Cancelar</Button><Button loading={save.isPending} onClick={submit}>Guardar</Button></>}>
      <p className="mb-3 text-sm text-muted">Registe apenas aptidão e restrições de função: a lei não permite guardar diagnóstico. A renovação preserva o histórico.</p>
      <FormGrid>
        <Input label="Número do cartão" value={f.card} onChange={set('card')} />
        <Select label="Resultado" value={f.result} onChange={set('result')} options={FITNESS} />
        <Input label="Data do exame" type="date" value={f.examDate} onChange={set('examDate')} />
        <Input label="Validade" type="date" value={f.expiry} onChange={set('expiry')} />
        <Select label="Prestador (registado)" value={f.provider} onChange={set('provider')} placeholder="Sem prestador registado"
          options={(providers.data ?? []).map((p) => ({ value: p.id!, label: p.name ?? '' }))} />
        <Input label="Clínica (se não registada)" value={f.clinic} onChange={set('clinic')} />
        <Input label="Médico responsável" value={f.doctor} onChange={set('doctor')} />
        <Input label="Restrições laborais" value={f.restrictions} onChange={set('restrictions')} />
        <Input label="Custo do exame (MT)" inputMode="decimal" value={f.cost} onChange={set('cost')} />
        <Input label="Nº da fatura" value={f.invoice} onChange={set('invoice')} />
        <Input label="Observações" value={f.notes} onChange={set('notes')} containerClassName="field-full" />
        <div className="field-full flex items-center gap-3">
          <Button size="sm" variant="outline" icon={<HiOutlinePaperClip />} onClick={() => fileRef.current?.click()}>Comprovativo (máx. 5 MB)</Button>
          <span className="text-sm text-muted">{file?.name ?? 'Nenhum ficheiro'}</span>
          <input ref={fileRef} type="file" accept=".pdf,.jpg,.jpeg,.png" className="hidden" onChange={(e) => { setFile(e.target.files?.[0] ?? null); e.target.value = ''; }} />
        </div>
      </FormGrid>
      <FormError error={error} />
    </Modal>
  );
}

export function HealthComplianceModal({ open, onClose }: { open: boolean; onClose: () => void }) {
  const [tab, setTab] = useState('missing');
  const from = `${new Date().getFullYear()}-01-01`, to = today();
  const missing = useApi(['hr', 'health-missing'], hrEmployeesApi.getEmployeesMissingHealthExam, { enabled: open });
  const costs = useApi(['hr', 'health-costs', from, to], () => hrEmployeesApi.getOccupationalHealthCosts(from, to), { enabled: open });
  const c = costs.data;
  return (
    <Modal open={open} onClose={onClose} title="Saúde ocupacional — conformidade e custos" size="lg" footer={<Button variant="outline" onClick={onClose}>Fechar</Button>}>
      <Tabs active={tab} onChange={setTab} tabs={[{ id: 'missing', label: `Sem exame (${missing.data?.length ?? 0})` }, { id: 'costs', label: 'Custos do ano' }]} />
      {tab === 'missing' ? (
        <>
          <p className="mb-3 text-sm text-muted">Trabalhadores no activo que nunca fizeram exame de aptidão. Quem nunca fez não aparece nos avisos de validade — é aqui que aparece.</p>
          <DataTable search={false} loading={missing.isLoading} rows={missing.data} rowKey={(m) => m.employeeId ?? 0} columns={[
            { key: 'employeeName', header: 'Trabalhador' },
            { key: 'role', header: 'Função', render: (m) => roleLabel(m.role) },
            { key: 'department', header: 'Departamento' },
            { key: 'hireDate', header: 'Admissão', render: (m) => fmtDate(m.hireDate) },
            { key: 'daysSinceHire', header: 'Dias sem exame', align: 'right', render: (m) => m.daysSinceHire ?? 'Admissão por registar' },
          ]} />
        </>
      ) : costs.isLoading || !c ? <Loading /> : (
        <>
          <p className="mb-3 text-sm text-muted">
            De {fmtDate(c.from)} a {fmtDate(c.to)} · {plural(c.examCount, 'exame', 'exames')} com custo · total {fmtMoney(c.total)} · por pagar {fmtMoney(c.pending)}.
            O exame de aptidão é encargo do empregador, nunca do trabalhador.
          </p>
          <DataTable search={false} rows={c.byProvider} rowKey={(_, i) => i} columns={[
            { key: 'providerName', header: 'Prestador' },
            { key: 'examCount', header: 'Exames', align: 'right' },
            { key: 'total', header: 'Total', align: 'right', render: (l) => fmtMoney(l.total) },
            { key: 'pending', header: 'Por pagar', align: 'right', render: (l) => fmtMoney(l.pending) },
          ]} />
        </>
      )}
    </Modal>
  );
}

/* ───────── Perfil do trabalhador ───────── */
export function ProfileModal({ employee, onClose }: { employee: EmployeeDTO | null; onClose: () => void }) {
  const id = employee?.id;
  const [tab, setTab] = useState('profile');
  useEffect(() => setTab('profile'), [employee]);
  const health = useApi(['hr', 'health-summary', id], () => hrEmployeesApi.getOccupationalHealthSummary(id!), { enabled: id != null });
  const payslips = useApi([...K.payslips], hrPayrollApi.getAllPayslips, { enabled: id != null });
  const absences = useApi([...K.absences], hrTimeSheetApi.getAllAbsences, { enabled: id != null });
  const vacations = useApi([...K.vacations], hrTimeSheetApi.getAllVacations, { enabled: id != null });
  if (!employee) return null;
  const mine = <T extends { employeeId?: number | null }>(xs?: T[]) => (xs ?? []).filter((x) => x.employeeId === id);
  const h = health.data;
  const seniority = (() => {
    if (!employee.hireDate) return 'Não disponível';
    const d = new Date(`${employee.hireDate}T00:00:00`), n = new Date();
    if (d > n) return 'Admissão futura';
    let months = (n.getFullYear() - d.getFullYear()) * 12 + n.getMonth() - d.getMonth();
    if (n.getDate() < d.getDate()) months--;
    const y = Math.floor(months / 12), m = months % 12;
    return [y ? plural(y, 'ano', 'anos') : '', m ? plural(m, 'mês', 'meses') : ''].filter(Boolean).join(' e ') || 'Menos de 1 mês';
  })();
  return (
    <Modal open onClose={onClose} title="Perfil do trabalhador" size="xl" footer={<Button variant="outline" onClick={onClose}>Fechar</Button>}>
      <div className="mb-4 flex items-center gap-4">
        <Avatar photo={employee.photo} name={employee.name} size={72} />
        <div>
          <div className="text-lg font-semibold">{employee.name}</div>
          <div className="text-sm text-muted">{roleLabel(employee.role)} · {employee.department || '—'}</div>
          <div className="mt-1"><Badge tone={employee.status === 'ACTIVE' ? 'green' : employee.status === 'SUSPENDED' ? 'amber' : 'red'}>{EMPLOYEE_STATUS[employee.status ?? ''] ?? employee.status ?? '—'}</Badge></div>
        </div>
      </div>
      <Tabs active={tab} onChange={setTab} tabs={[
        { id: 'profile', label: 'Perfil' }, { id: 'payslips', label: 'Recibos' }, { id: 'absences', label: 'Faltas' }, { id: 'vacations', label: 'Férias' },
      ]} />
      {tab === 'profile' && (
        <div className="space-y-4">
          <h4 className="text-sm font-semibold">Dados pessoais</h4>
          <DetailList items={[
            ['Número interno', employee.employeeNumber || '—'], ['Email', employee.email || '—'], ['Telefone', employee.phone || '—'],
            ['Admissão', fmtDate(employee.hireDate)], ['Antiguidade', seniority], ['Fim do contrato', fmtDate(employee.contractEndDate)],
          ]} />
          <h4 className="text-sm font-semibold">Fiscal e salarial</h4>
          <DetailList items={[
            ['NUIT', employee.taxId || '—'], ['Nº INSS', employee.inssNumber || '—'], ['Dependentes IRPS', employee.dependentsCount],
            ['Salário base', fmtMoney(employee.baseSalary)], ['Banco', employee.bankName || '—'], ['Conta bancária', employee.bankAccount || '—'],
          ]} />
          <h4 className="text-sm font-semibold">Acesso ao sistema e aptidão médica</h4>
          <DetailList items={[
            ['Conta ligada', employee.username || 'Não'],
            ['Aptidão médica', h?.hasExam ? fitnessLabel(h.fitnessResult) : 'Não registado'],
            ['Data do exame', fmtDate(h?.examDate)],
            ['Validade', h?.hasExam ? healthSituation(h.validityStatus, h.daysUntilExpiry) : 'Agendar exame de admissão ou periódico'],
          ]} />
        </div>
      )}
      {tab === 'payslips' && (
        <DataTable search={false} rows={mine(payslips.data)} loading={payslips.isLoading} empty={<p className="py-6 text-center text-sm text-muted">Nenhum recibo encontrado para este trabalhador.</p>} columns={[
          { key: 'payslipNumber', header: 'Nº recibo' },
          { key: 'period', header: 'Período', value: (p) => period(p.month ?? 0, p.year ?? 0) },
          { key: 'grossPay', header: 'Bruto', align: 'right', render: (p) => fmtMoney(p.grossPay) },
          { key: 'totalDeductions', header: 'Descontos', align: 'right', render: (p) => fmtMoney(p.totalDeductions) },
          { key: 'netPay', header: 'Líquido', align: 'right', render: (p) => fmtMoney(p.netPay) },
          { key: 'status', header: 'Estado', render: (p) => <StatusBadge status={p.status} /> },
        ]} />
      )}
      {tab === 'absences' && (
        <DataTable search={false} rows={mine(absences.data)} loading={absences.isLoading} empty={<p className="py-6 text-center text-sm text-muted">Nenhuma falta encontrada para este trabalhador.</p>} columns={[
          { key: 'absenceType', header: 'Tipo', value: (a) => absenceLabel(a.absenceType) },
          { key: 'startDate', header: 'Início', render: (a) => fmtDate(a.startDate) },
          { key: 'endDate', header: 'Fim', render: (a) => fmtDate(a.endDate) },
          { key: 'totalDays', header: 'Dias', align: 'right' },
          { key: 'reason', header: 'Motivo' },
        ]} />
      )}
      {tab === 'vacations' && (
        <DataTable search={false} rows={mine(vacations.data)} loading={vacations.isLoading} empty={<p className="py-6 text-center text-sm text-muted">Nenhum pedido de férias encontrado para este trabalhador.</p>} columns={[
          { key: 'startDate', header: 'Início', render: (v) => fmtDate(v.startDate) },
          { key: 'endDate', header: 'Fim', render: (v) => fmtDate(v.endDate) },
          { key: 'totalDays', header: 'Dias úteis', align: 'right' },
          { key: 'status', header: 'Decisão', render: (v) => <StatusBadge status={v.status} /> },
        ]} />
      )}
    </Modal>
  );
}
