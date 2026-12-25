/** Separador Ponto — HRTimeSheetPanel + HrTimeEntryDialog + HrOvertimeRatesDialog. */
import { useEffect, useState } from 'react';
import { HiOutlinePlus, HiOutlineLockClosed, HiOutlineLockOpen, HiOutlineArrowDownTray } from 'react-icons/hi2';
import { Button, ConfirmDialog, DataTable, FormGrid, Input, Modal, ReasonDialog, Select, Tabs, type Column } from '@/components/ui';
import { useAction, useApi } from '@/hooks/api';
import { hrTimeSheetApi } from '@/api/modules/hrTimeSheet';
import { hrExpensesApi } from '@/api/modules/hrExpenses';
import { fmtDate, fmtNumber, today } from '@/lib/format';
import type { CreateTimeEntryRequest, SaveOvertimeRateConfigRequest, TimeEntryDTO, TimeSheetLineDTO } from '@/contracts/generated';
import { EmployeeSelect, FormError, HR, K, MONTHS, RowMenu, blank, exportCsv, useEmployees } from './shared';

export default function TimeSheetTab() {
  const now = new Date();
  const [year, setYear] = useState(now.getFullYear());
  const [month, setMonth] = useState(now.getMonth() + 1);
  const [view, setView] = useState('sheet');
  const sheet = useApi([...K.timesheet, year, month], () => hrTimeSheetApi.getMonthlySheet(year, month));
  const entries = useApi([...K.timesheet, 'entries', year, month], () => hrTimeSheetApi.getTimeEntries(year, month), { enabled: view === 'entries' });
  const [entryOpen, setEntryOpen] = useState(false);
  const [ratesOpen, setRatesOpen] = useState(false);
  const [closing, setClosing] = useState(false);
  const [reopening, setReopening] = useState(false);
  const [deleting, setDeleting] = useState<TimeEntryDTO | null>(null);

  const close = useAction(() => hrTimeSheetApi.closeTimeSheet(year, month), { success: 'Folha de ponto fechada.', invalidate: [[...K.timesheet]], onSuccess: () => setClosing(false) });
  const reopen = useAction((reason: string) => hrTimeSheetApi.reopenTimeSheet(year, month, reason), { success: 'Folha de ponto reaberta.', invalidate: [[...K.timesheet]], onSuccess: () => setReopening(false) });
  const del = useAction((e: TimeEntryDTO) => hrTimeSheetApi.deleteTimeEntry(e.id!), { success: 'Marcação eliminada.', invalidate: [[...K.timesheet]], onSuccess: () => setDeleting(null) });

  const s = sheet.data;
  const lines = s?.lines ?? [];
  const cols: Column<TimeSheetLineDTO>[] = [
    { key: 'employeeName', header: 'Colaborador' },
    { key: 'expectedDays', header: 'Dias prev.', wideOnly: true, align: 'right' },
    { key: 'workedDays', header: 'Dias trab.', align: 'right' },
    { key: 'missingDays', header: 'Sem marcação', align: 'right' },
    { key: 'normalHours', header: 'H. normais', align: 'right', render: (l) => fmtNumber(l.normalHours) },
    { key: 'overtimeDayHours', header: 'Extra dia', align: 'right', render: (l) => fmtNumber(l.overtimeDayHours) },
    { key: 'overtimeNightHours', header: 'Extra noite', align: 'right', render: (l) => fmtNumber(l.overtimeNightHours) },
    { key: 'restDayHours', header: 'Descanso/feriado', wideOnly: true, align: 'right', render: (l) => fmtNumber(l.restDayHours) },
    { key: 'lateArrivals', header: 'Atrasos', align: 'right' },
  ];
  const entryCols: Column<TimeEntryDTO>[] = [
    { key: 'entryDate', header: 'Data', render: (e) => fmtDate(e.entryDate) },
    { key: 'employeeName', header: 'Colaborador' },
    { key: 'checkIn', header: 'Entrada', render: (e) => e.checkIn?.slice(0, 5) ?? '—' },
    { key: 'checkOut', header: 'Saída', render: (e) => e.checkOut?.slice(0, 5) ?? '—' },
    { key: 'breakMinutes', header: 'Pausa (min)', align: 'right' },
    { key: 'workedHours', header: 'Horas', align: 'right', render: (e) => fmtNumber(e.workedHours) },
    { key: 'sourceLabel', header: 'Origem' },
    { key: 'recordedBy', header: 'Registado por' },
    { key: 'notes', header: 'Observação' },
    { key: 'actions', header: '', align: 'right', sortable: false, render: (e) => s?.closed ? null : <Button size="xs" variant="ghost" onClick={() => setDeleting(e)}>Eliminar</Button> },
  ];
  const exportSheet = () => exportCsv(`folha-ponto-${year}-${String(month).padStart(2, '0')}.csv`,
    ['Colaborador', 'Dias prev.', 'Dias trab.', 'Sem marcação', 'H. normais', 'Extra dia', 'Extra noite', 'Descanso/feriado', 'Atrasos'],
    lines.map((l) => [l.employeeName, l.expectedDays, l.workedDays, l.missingDays, l.normalHours, l.overtimeDayHours, l.overtimeNightHours, l.restDayHours, l.lateArrivals]));

  const filters = (
    <>
      <Input type="number" className="w-24" min={2000} max={2100} value={year} onChange={(e) => setYear(Number(e.target.value))} />
      <Select value={month} onChange={(e) => setMonth(Number(e.target.value))} options={MONTHS.map((m, i) => ({ value: i + 1, label: m }))} />
      {s && <span className="text-sm text-muted">• {s.statusLabel ?? s.status}{s.closedBy ? ` por ${s.closedBy}` : ''}</span>}
      <RowMenu label="Folha de ponto" items={[
        { label: 'Configurar acréscimos', onClick: () => setRatesOpen(true) },
        { label: 'Exportar (CSV)', icon: <HiOutlineArrowDownTray />, onClick: exportSheet },
      ]} />
      {s?.closed
        ? <Button variant="outline" icon={<HiOutlineLockOpen />} onClick={() => setReopening(true)}>Reabrir mês</Button>
        : <Button variant="outline" icon={<HiOutlineLockClosed />} onClick={() => setClosing(true)} disabled={!s}>Fechar mês</Button>}
      <Button variant="success" icon={<HiOutlinePlus />} onClick={() => setEntryOpen(true)}>Registar marcação</Button>
    </>
  );

  return (
    <>
      <Tabs active={view} onChange={setView} tabs={[{ id: 'sheet', label: 'Resumo mensal' }, { id: 'entries', label: 'Marcações' }]} />
      {view === 'sheet'
        ? <DataTable columns={cols} rows={lines} rowKey={(l) => l.employeeId ?? 0} loading={sheet.isLoading} searchPlaceholder="Colaborador…" toolbar={filters} />
        : <DataTable columns={entryCols} rows={entries.data} loading={entries.isLoading} searchPlaceholder="Colaborador…" toolbar={filters} />}
      <TimeEntryModal open={entryOpen} onClose={() => setEntryOpen(false)} />
      <OvertimeRatesModal open={ratesOpen} onClose={() => setRatesOpen(false)} />
      <ConfirmDialog open={closing} onClose={() => setClosing(false)} loading={close.isPending} tone="primary" title="Fechar mês" confirmLabel="Fechar mês"
        message={`Fechar a folha de ponto de ${month}/${year}? Depois de fechada só se altera com reabertura justificada.`} onConfirm={() => close.mutate()} />
      <ReasonDialog open={reopening} onClose={() => setReopening(false)} title={`Reabrir folha de ponto — ${month}/${year}`} label="Motivo da reabertura"
        confirmLabel="Reabrir" loading={reopen.isPending} onConfirm={(r) => reopen.mutate(r)} />
      <ConfirmDialog open={!!deleting} onClose={() => setDeleting(null)} loading={del.isPending} title="Eliminar marcação" confirmLabel="Eliminar"
        message={`Eliminar a marcação de ${deleting?.employeeName ?? ''} em ${fmtDate(deleting?.entryDate)}?`} onConfirm={() => deleting && del.mutate(deleting)} />
    </>
  );
}

function TimeEntryModal({ open, onClose }: { open: boolean; onClose: () => void }) {
  const employees = useEmployees();
  const [employeeId, setEmployeeId] = useState<number | ''>('');
  const [date, setDate] = useState(today());
  const [checkIn, setIn] = useState('08:00');
  const [checkOut, setOut] = useState('17:00');
  const [pause, setPause] = useState(60);
  const [notes, setNotes] = useState('');
  const [error, setError] = useState<string | null>(null);
  useEffect(() => { if (open) { setEmployeeId(''); setDate(today()); setIn('08:00'); setOut('17:00'); setPause(60); setNotes(''); setError(null); } }, [open]);
  const save = useAction((req: CreateTimeEntryRequest) => hrTimeSheetApi.recordTimeEntry(req), {
    success: 'Marcação registada.', invalidate: [[...K.timesheet]], onSuccess: onClose,
  });
  const submit = () => {
    if (!employeeId) return setError('Seleccione o colaborador.');
    if (!/^\d{2}:\d{2}$/.test(checkIn) || !/^\d{2}:\d{2}$/.test(checkOut)) return setError('Hora inválida. Use o formato HH:mm.');
    save.mutate({ employeeId, entryDate: date, checkIn, checkOut, breakMinutes: pause, source: 'MANUAL', notes: blank(notes) });
  };
  return (
    <Modal open={open} onClose={onClose} title="Registar marcação"
      footer={<><Button variant="outline" onClick={onClose}>Cancelar</Button><Button loading={save.isPending} onClick={submit}>Guardar</Button></>}>
      <p className="mb-3 text-sm text-muted">Marcação de ponto.</p>
      <FormGrid>
        <EmployeeSelect employees={employees.data ?? []} value={employeeId} onChange={setEmployeeId} />
        <Input label="Data" type="date" value={date} onChange={(e) => setDate(e.target.value)} />
        <Input label="Entrada" type="time" value={checkIn} onChange={(e) => setIn(e.target.value)} />
        <Input label="Saída" type="time" value={checkOut} onChange={(e) => setOut(e.target.value)} />
        <Input label="Pausa (minutos)" type="number" min={0} max={480} step={15} value={pause} onChange={(e) => setPause(Math.max(0, Math.min(480, Number(e.target.value) || 0)))} />
        <Input label="Observação" value={notes} onChange={(e) => setNotes(e.target.value)} />
      </FormGrid>
      <FormError error={error} />
    </Modal>
  );
}

function OvertimeRatesModal({ open, onClose }: { open: boolean; onClose: () => void }) {
  const rates = useApi([...HR, 'overtime-rates'], hrExpensesApi.getOvertimeRates, { enabled: open });
  const [f, setF] = useState({ name: '', from: '', day: '', night: '', rest: '', basis: '' });
  const [error, setError] = useState<string | null>(null);
  useEffect(() => {
    if (!open || rates.isLoading) return;
    const c = (rates.data ?? []).find((r) => r.active);
    setF({
      name: c?.name ?? 'Acréscimos de hora extra', from: today().slice(0, 8) + '01',
      day: c?.dayMultiplier != null ? String(c.dayMultiplier) : '', night: c?.nightMultiplier != null ? String(c.nightMultiplier) : '',
      rest: c?.restDayMultiplier != null ? String(c.restDayMultiplier) : '', basis: c?.legalBasis ?? '',
    });
    setError(null);
  }, [open, rates.isLoading, rates.data]);
  const save = useAction((req: SaveOvertimeRateConfigRequest) => hrExpensesApi.saveOvertimeRates(req), {
    success: () => `Acréscimos «${f.name.trim()}» gravados; os recibos passam a valorizar horas extra por eles.`, invalidate: [[...HR, 'overtime-rates']], onSuccess: onClose,
  });
  const submit = () => {
    const d = Number(f.day.trim()), n = Number(f.night.trim()), r = Number(f.rest.trim());
    if (![d, n, r].every((x) => f.day.trim() && f.night.trim() && f.rest.trim() && Number.isFinite(x))) return setError('Introduza números, por exemplo 1.50.');
    save.mutate({ name: f.name.trim(), effectiveFrom: f.from || null, effectiveTo: null, dayMultiplier: d, nightMultiplier: n, restDayMultiplier: r, legalBasis: blank(f.basis) });
  };
  const set = (k: keyof typeof f) => (e: { target: { value: string } }) => setF({ ...f, [k]: e.target.value });
  return (
    <Modal open={open} onClose={onClose} title="Acréscimos de hora extra"
      footer={<><Button variant="outline" onClick={onClose}>Cancelar</Button><Button loading={save.isPending} onClick={submit}>Guardar</Button></>}>
      <p className="mb-3 text-sm text-muted">Multiplicadores sobre o valor/hora normal. Confirme-os com o contabilista da empresa — não são valores que o sistema possa decidir.</p>
      <FormGrid>
        <Input label="Nome" value={f.name} onChange={set('name')} />
        <Input label="Vigora a partir de" type="date" value={f.from} onChange={set('from')} />
        <Input label="Extra diurna (ex.: 1.50)" inputMode="decimal" value={f.day} onChange={set('day')} />
        <Input label="Extra nocturna" inputMode="decimal" value={f.night} onChange={set('night')} />
        <Input label="Dia de descanso/feriado" inputMode="decimal" value={f.rest} onChange={set('rest')} />
        <Input label="Base legal" value={f.basis} onChange={set('basis')} />
      </FormGrid>
      <FormError error={error} />
    </Modal>
  );
}
