/** Separador Férias — HRVacationsPanel + HrVacationsViewCoordinator + HrVacationFormDialog + subsídio de férias (HRBonusActions). */
import { useEffect, useMemo, useState } from 'react';
import { HiOutlinePlus, HiOutlineArrowDownTray } from 'react-icons/hi2';
import { Button, ConfirmDialog, DataTable, DetailList, FormGrid, Input, Loading, Modal, ReasonDialog, Select, StatusBadge, type Column } from '@/components/ui';
import { useAction, useApi } from '@/hooks/api';
import { hrTimeSheetApi } from '@/api/modules/hrTimeSheet';
import { hrPayrollApi } from '@/api/modules/hrPayroll';
import { fmtDate, fmtMoney, today } from '@/lib/format';
import type { CreateVacationRequest, VacationDTO } from '@/contracts/generated';
import { EmployeeSelect, FormError, HR, K, RowMenu, blank, exportCsv, useEmployees } from './shared';

const STATUSES = [{ value: 'PENDING', label: 'Pendente' }, { value: 'APPROVED', label: 'Aprovado' }, { value: 'REJECTED', label: 'Rejeitado' }, { value: 'CANCELLED', label: 'Cancelado' }];

export default function VacationsTab() {
  const vacations = useApi([...K.vacations], hrTimeSheetApi.getAllVacations);
  const [status, setStatus] = useState('');
  const [from, setFrom] = useState('');
  const [to, setTo] = useState('');
  const [createOpen, setCreateOpen] = useState(false);
  const [approving, setApproving] = useState<VacationDTO | null>(null);
  const [rejecting, setRejecting] = useState<VacationDTO | null>(null);
  const [allowance, setAllowance] = useState<VacationDTO | null>(null);

  const decide = useAction(({ v, approve, reason }: { v: VacationDTO; approve: boolean; reason: string | null }) => hrTimeSheetApi.decideVacation(v.id!, approve, reason), {
    success: (r) => (r?.status === 'REJECTED' ? 'Pedido de férias rejeitado.' : 'Pedido de férias aprovado.'),
    invalidate: [[...HR]], onSuccess: () => { setApproving(null); setRejecting(null); },
  });
  const rows = useMemo(() => (vacations.data ?? []).filter((v) => (!status || v.status?.toUpperCase() === status)
    && (!from || (v.startDate ?? '') >= from) && (!to || (v.startDate ?? '') <= to)), [vacations.data, status, from, to]);

  const cols: Column<VacationDTO>[] = [
    { key: 'id', header: 'ID' },
    { key: 'employeeName', header: 'Colaborador' },
    { key: 'startDate', header: 'Início', render: (v) => fmtDate(v.startDate) },
    { key: 'endDate', header: 'Fim', render: (v) => fmtDate(v.endDate) },
    { key: 'totalDays', header: 'Dias', align: 'right' },
    { key: 'yearReference', header: 'Ano ref.', align: 'right' },
    { key: 'status', header: 'Estado', render: (v) => <StatusBadge status={v.status} /> },
    { key: 'decisionBy', header: 'Decidido por' },
    {
      key: 'actions', header: '', align: 'right', sortable: false, render: (v) => (
        <RowMenu items={[
          // Leave requests are outside segregation of duties (docs/PERMISSOES_PROFISSIONAIS_SPEC.md §3.3).
          { label: 'Aprovar', onClick: () => setApproving(v), hidden: v.status !== 'PENDING' }, // harness-allow: SD-UI-01 leave request
          { label: 'Rejeitar', danger: true, onClick: () => setRejecting(v), hidden: v.status !== 'PENDING' }, // harness-allow: SD-UI-01 leave request
          { label: 'Subsídio de férias', onClick: () => setAllowance(v) },
        ]} />
      ),
    },
  ];
  const exportList = () => exportCsv('ferias.csv', ['ID', 'Colaborador', 'Início', 'Fim', 'Dias', 'Ano Ref.', 'Estado', 'Decidido Por'],
    rows.map((v) => [v.id, v.employeeName, v.startDate, v.endDate, v.totalDays, v.yearReference, v.status, v.decisionBy]));

  return (
    <>
      <DataTable columns={cols} rows={rows} loading={vacations.isLoading} searchPlaceholder="Colaborador ou decisor…"
        toolbar={<>
          <Select value={status} onChange={(e) => setStatus(e.target.value)} placeholder="Todos os estados" options={STATUSES} />
          <Input type="date" value={from} onChange={(e) => setFrom(e.target.value)} title="Início desde" />
          <Input type="date" value={to} onChange={(e) => setTo(e.target.value)} title="Início até" />
          <Button variant="outline" icon={<HiOutlineArrowDownTray />} onClick={exportList}>Exportar</Button>
          <Button variant="success" icon={<HiOutlinePlus />} onClick={() => setCreateOpen(true)}>Novo pedido</Button>
        </>} />
      <CreateVacationModal open={createOpen} onClose={() => setCreateOpen(false)} />
      <VacationAllowanceModal vacation={allowance} onClose={() => setAllowance(null)} />
      <ConfirmDialog open={!!approving} onClose={() => setApproving(null)} loading={decide.isPending} tone="success" title="Aprovar férias" confirmLabel="Aprovar"
        message={`Aprovar ${approving?.totalDays ?? 0} dia(s) de férias de ${approving?.employeeName ?? ''} (${fmtDate(approving?.startDate)} a ${fmtDate(approving?.endDate)})?`}
        onConfirm={() => approving && decide.mutate({ v: approving, approve: true, reason: null })} />
      <ReasonDialog open={!!rejecting} onClose={() => setRejecting(null)} title={`Rejeitar pedido de férias — ${rejecting?.employeeName ?? ''}`} label="Motivo da rejeição"
        confirmLabel="Rejeitar" loading={decide.isPending} onConfirm={(reason) => rejecting && decide.mutate({ v: rejecting, approve: false, reason })} />
    </>
  );
}

function CreateVacationModal({ open, onClose }: { open: boolean; onClose: () => void }) {
  const employees = useEmployees();
  const plus15 = () => { const d = new Date(); d.setDate(d.getDate() + 15); return new Date(d.getTime() - d.getTimezoneOffset() * 60000).toISOString().slice(0, 10); };
  const [employeeId, setEmployeeId] = useState<number | ''>('');
  const [start, setStart] = useState(today());
  const [end, setEnd] = useState(plus15());
  const [year, setYear] = useState(new Date().getFullYear());
  const [notes, setNotes] = useState('');
  const [error, setError] = useState<string | null>(null);
  useEffect(() => { if (open) { setEmployeeId(''); setStart(today()); setEnd(plus15()); setYear(new Date().getFullYear()); setNotes(''); setError(null); } }, [open]);
  const emp = (employees.data ?? []).find((e) => e.id === employeeId);
  const save = useAction((req: CreateVacationRequest) => hrTimeSheetApi.submitVacation(req), {
    success: () => `Pedido de férias de ${emp?.name ?? ''} submetido.`, invalidate: [[...HR]], onSuccess: onClose,
  });
  return (
    <Modal open={open} onClose={onClose} title="Novo pedido de férias"
      footer={<><Button variant="outline" onClick={onClose}>Cancelar</Button>
        <Button loading={save.isPending} onClick={() => {
          if (!employeeId) return setError('Seleccione o colaborador.');
          save.mutate({ employeeId, startDate: start, endDate: end, yearReference: year, notes: blank(notes) });
        }}>Submeter</Button></>}>
      <p className="mb-3 text-sm text-muted">Marcação de férias do colaborador.</p>
      <FormGrid>
        <EmployeeSelect employees={employees.data ?? []} value={employeeId} onChange={setEmployeeId} />
        <Input label="Ano de referência" type="number" min={2000} max={2100} value={year} onChange={(e) => setYear(Number(e.target.value))} />
        <Input label="Data início" type="date" value={start} onChange={(e) => setStart(e.target.value)} />
        <Input label="Data fim" type="date" value={end} onChange={(e) => setEnd(e.target.value)} />
        <Input label="Observações" value={notes} onChange={(e) => setNotes(e.target.value)} containerClassName="field-full" />
      </FormGrid>
      <FormError error={error} />
    </Modal>
  );
}

function VacationAllowanceModal({ vacation, onClose }: { vacation: VacationDTO | null; onClose: () => void }) {
  const id = vacation?.id;
  const q = useApi([...HR, 'vacation-allowance', id], () => hrPayrollApi.getVacationAllowance(id!), { enabled: id != null, retry: false });
  const [confirming, setConfirming] = useState(false);
  useEffect(() => setConfirming(false), [vacation]);
  const pay = useAction(() => hrPayrollApi.payVacationAllowance(id!), {
    success: (p) => `Subsídio de férias pago · ${fmtMoney(p?.amount)}.`, invalidate: [[...HR]], onSuccess: onClose,
  });
  const d = q.data;
  return (
    <>
      <Modal open={!!vacation && !confirming} onClose={onClose} title="Subsídio de férias" size="sm"
        footer={<><Button variant="outline" onClick={onClose}>Fechar</Button><Button disabled={!d} onClick={() => setConfirming(true)}>Pagar</Button></>}>
        <p className="mb-3 text-sm text-muted">Apuramento do pedido aprovado.</p>
        {q.isLoading ? <Loading /> : q.error ? <p className="text-sm text-red-600">{q.error.message}</p> : d && (
          <DetailList items={[
            ['Colaborador', d.employeeName], ['Pedido de férias', `#${d.vacationId}`],
            ['Período', `${fmtDate(vacation?.startDate)} a ${fmtDate(vacation?.endDate)}`], ['Dias', d.days],
            ['Valor diário', fmtMoney(d.dailyRate)], ['Total', fmtMoney(d.amount)],
          ]} />
        )}
      </Modal>
      <ConfirmDialog open={!!vacation && confirming} onClose={() => setConfirming(false)} loading={pay.isPending} tone="primary" title="Confirmar pagamento" confirmLabel="Pagar"
        message={`Pagar ${fmtMoney(d?.amount)} de subsídio de férias a ${d?.employeeName ?? ''}?`} onConfirm={() => pay.mutate()} />
    </>
  );
}
