/** Separador Faltas — HRPanel.buildAbsencesTab + HRAbsenceFormDialog + HREmployeeActions.justifyAbsence. */
import { useEffect, useMemo, useState } from 'react';
import { HiOutlinePlus, HiOutlineArrowDownTray } from 'react-icons/hi2';
import { Button, Checkbox, ConfirmDialog, DataTable, FormGrid, Input, Modal, Select, type Column } from '@/components/ui';
import { useAction, useApi } from '@/hooks/api';
import { hrTimeSheetApi } from '@/api/modules/hrTimeSheet';
import { fmtDate, today } from '@/lib/format';
import type { AbsenceDTO, CreateAbsenceRequest } from '@/contracts/generated';
import { ABSENCE_TYPE_LABELS, EmployeeSelect, FormError, HR, K, RowMenu, absenceLabel, blank, days, exportCsv, useEmployees } from './shared';

/** HRPanel.ABSENCE_TYPES */
const CREATE_TYPES = ['JUSTIFIED', 'UNJUSTIFIED', 'SICK', 'MATERNITY', 'OTHER'];
/** HREmployeeActions.ABSENCE_TYPES / LABELS */
const JUSTIFY_TYPES = [
  { value: 'JUSTIFIED', label: 'Justificada (remunerada)' }, { value: 'SICK', label: 'Baixa médica (remunerada)' },
  { value: 'MATERNITY', label: 'Maternidade (remunerada)' }, { value: 'UNJUSTIFIED', label: 'Injustificada (desconta)' },
  { value: 'UNPAID_LEAVE', label: 'Licença sem vencimento (desconta)' },
];
const FILTER_TYPES = ['PENDING_JUSTIFICATION', 'JUSTIFIED', 'UNJUSTIFIED', 'SICK', 'MATERNITY', 'UNPAID_LEAVE'];

export default function AbsencesTab() {
  const absences = useApi([...K.absences], hrTimeSheetApi.getAllAbsences);
  const [type, setType] = useState('');
  const [from, setFrom] = useState('');
  const [to, setTo] = useState('');
  const [createOpen, setCreateOpen] = useState(false);
  const [justifying, setJustifying] = useState<AbsenceDTO | null>(null);
  const [deleting, setDeleting] = useState<AbsenceDTO | null>(null);
  const del = useAction((a: AbsenceDTO) => hrTimeSheetApi.deleteAbsence(a.id!), {
    success: 'Falta eliminada.', invalidate: [[...HR]], onSuccess: () => setDeleting(null),
  });

  const rows = useMemo(() => (absences.data ?? []).filter((a) => (!type || a.absenceType === type)
    && (!from || (a.startDate ?? '') >= from) && (!to || (a.startDate ?? '') <= to)), [absences.data, type, from, to]);

  const cols: Column<AbsenceDTO>[] = [
    { key: 'id', header: 'ID' },
    { key: 'employeeName', header: 'Colaborador' },
    { key: 'absenceType', header: 'Tipo', value: (a) => absenceLabel(a.absenceType) },
    { key: 'startDate', header: 'Início', render: (a) => fmtDate(a.startDate) },
    { key: 'endDate', header: 'Fim', render: (a) => fmtDate(a.endDate) },
    { key: 'totalDays', header: 'Dias', align: 'right' },
    { key: 'hasSupportingDocument', header: 'Justificada', render: (a) => (a.hasSupportingDocument ? 'Sim' : 'Não') },
    { key: 'reason', header: 'Motivo' },
    {
      key: 'actions', header: '', align: 'right', sortable: false, render: (a) => (
        <RowMenu items={[{ label: 'Justificar', onClick: () => setJustifying(a) }, { label: 'Eliminar', danger: true, onClick: () => setDeleting(a) }]} />
      ),
    },
  ];
  const exportList = () => exportCsv('faltas.csv', ['ID', 'Colaborador', 'Tipo', 'Início', 'Fim', 'Dias', 'Justificada', 'Motivo'],
    rows.map((a) => [a.id, a.employeeName, absenceLabel(a.absenceType), a.startDate, a.endDate, a.totalDays, a.hasSupportingDocument ? 'Sim' : 'Não', a.reason]));

  return (
    <>
      <DataTable columns={cols} rows={rows} loading={absences.isLoading} searchPlaceholder="Colaborador ou motivo…"
        toolbar={<>
          <Select value={type} onChange={(e) => setType(e.target.value)} placeholder="Todos os tipos" options={FILTER_TYPES.map((t) => ({ value: t, label: absenceLabel(t) }))} />
          <Input type="date" value={from} onChange={(e) => setFrom(e.target.value)} title="Início desde" />
          <Input type="date" value={to} onChange={(e) => setTo(e.target.value)} title="Início até" />
          <Button variant="outline" icon={<HiOutlineArrowDownTray />} onClick={exportList}>Exportar</Button>
          <Button variant="success" icon={<HiOutlinePlus />} onClick={() => setCreateOpen(true)}>Registar falta</Button>
        </>} />
      <CreateAbsenceModal open={createOpen} onClose={() => setCreateOpen(false)} />
      <JustifyAbsenceModal absence={justifying} onClose={() => setJustifying(null)} />
      <ConfirmDialog open={!!deleting} onClose={() => setDeleting(null)} loading={del.isPending} title="Eliminar falta" confirmLabel="Eliminar"
        message="Tem certeza que deseja eliminar a falta seleccionada?" onConfirm={() => deleting && del.mutate(deleting)} />
    </>
  );
}

function CreateAbsenceModal({ open, onClose }: { open: boolean; onClose: () => void }) {
  const employees = useEmployees();
  const [employeeId, setEmployeeId] = useState<number | ''>('');
  const [type, setType] = useState('JUSTIFIED');
  const [start, setStart] = useState(today());
  const [end, setEnd] = useState(today());
  const [reason, setReason] = useState('');
  const [doc, setDoc] = useState(false);
  const [error, setError] = useState<string | null>(null);
  useEffect(() => { if (open) { setEmployeeId(''); setType('JUSTIFIED'); setStart(today()); setEnd(today()); setReason(''); setDoc(false); setError(null); } }, [open]);
  const emp = (employees.data ?? []).find((e) => e.id === employeeId);
  const save = useAction((req: CreateAbsenceRequest) => hrTimeSheetApi.recordAbsence(req), {
    success: () => `Falta de ${emp?.name ?? ''} registada.`, invalidate: [[...HR]], onSuccess: onClose,
  });
  return (
    <Modal open={open} onClose={onClose} title="Registar falta"
      footer={<><Button variant="outline" onClick={onClose}>Cancelar</Button>
        <Button loading={save.isPending} onClick={() => {
          if (!employeeId) return setError('Seleccione o colaborador.');
          save.mutate({ employeeId, absenceType: type, startDate: start, endDate: end, reason: blank(reason), hasSupportingDocument: doc });
        }}>Registar</Button></>}>
      <p className="mb-3 text-sm text-muted">Ausência do colaborador.</p>
      <FormGrid>
        <EmployeeSelect employees={employees.data ?? []} value={employeeId} onChange={setEmployeeId} />
        <Select label="Tipo de falta" value={type} onChange={(e) => setType(e.target.value)} options={CREATE_TYPES.map((t) => ({ value: t, label: ABSENCE_TYPE_LABELS[t] ?? t }))} />
        <Input label="Data início" type="date" value={start} onChange={(e) => setStart(e.target.value)} />
        <Input label="Data fim" type="date" value={end} onChange={(e) => setEnd(e.target.value)} />
        <Input label="Motivo" value={reason} onChange={(e) => setReason(e.target.value)} containerClassName="field-full" />
        <Checkbox label="Possui documento de justificação" checked={doc} onChange={setDoc} />
      </FormGrid>
      <FormError error={error} />
    </Modal>
  );
}

function JustifyAbsenceModal({ absence, onClose }: { absence: AbsenceDTO | null; onClose: () => void }) {
  const [type, setType] = useState('JUSTIFIED');
  const [reason, setReason] = useState('');
  const [doc, setDoc] = useState(false);
  useEffect(() => { if (absence) { setType('JUSTIFIED'); setReason(''); setDoc(false); } }, [absence]);
  const save = useAction(() => hrTimeSheetApi.justifyAbsence(absence!.id!, type, reason.trim(), doc), {
    success: 'Falta justificada.', invalidate: [[...HR]], onSuccess: onClose,
  });
  return (
    <Modal open={!!absence} onClose={onClose} title="Justificar falta" size="sm"
      footer={<><Button variant="outline" onClick={onClose}>Cancelar</Button><Button disabled={!reason.trim()} loading={save.isPending} onClick={() => save.mutate()}>Justificar</Button></>}>
      <p className="mb-3 text-sm text-muted">
        {absence?.employeeName} — {fmtDate(absence?.startDate)} ({days(absence?.totalDays)}), actualmente {absenceLabel(absence?.absenceType)}
      </p>
      <div className="form-flow">
        <Select label="Passa a ser" value={type} onChange={(e) => setType(e.target.value)} options={JUSTIFY_TYPES} />
        <Input label="Motivo (obrigatório)" required value={reason} onChange={(e) => setReason(e.target.value)} />
        <Checkbox label="Com documento comprovativo" checked={doc} onChange={setDoc} />
      </div>
    </Modal>
  );
}
