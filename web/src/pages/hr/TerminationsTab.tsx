/** Separador Cessações — HRTerminationsPanel + HRTerminationsOperationsCoordinator + HrTerminationFormDialog. */
import { useEffect, useMemo, useState } from 'react';
import { HiOutlineUserMinus } from 'react-icons/hi2';
import { Badge, Button, Checkbox, ConfirmDialog, DataTable, FormGrid, Input, Modal, Select, type Column } from '@/components/ui';
import { useAction, useApi } from '@/hooks/api';
import { hrExpensesApi } from '@/api/modules/hrExpenses';
import { fmtDate, fmtMoney, today } from '@/lib/format';
import type { CreateTerminationRequest, TerminationDTO } from '@/contracts/generated';
import { EmployeeSelect, FormError, HR, K, RowMenu, blank, num, useEmployees, useSensitivePrint } from './shared';

const REASONS = [
  { value: 'INICIATIVA_TRABALHADOR', label: 'Iniciativa do trabalhador' }, { value: 'INICIATIVA_EMPREGADOR', label: 'Iniciativa do empregador' },
  { value: 'MUTUO_ACORDO', label: 'Mútuo acordo' }, { value: 'FIM_DO_TERMO', label: 'Fim do termo' }, { value: 'JUSTA_CAUSA', label: 'Justa causa' },
];

export default function TerminationsTab() {
  const terminations = useApi([...K.terminations], hrExpensesApi.getTerminations);
  const [status, setStatus] = useState('');
  const [from, setFrom] = useState('');
  const [to, setTo] = useState('');
  const [createOpen, setCreateOpen] = useState(false);
  const [paying, setPaying] = useState<TerminationDTO | null>(null);
  const printer = useSensitivePrint();
  const pay = useAction((t: TerminationDTO) => hrExpensesApi.paySettlement(t.id!), {
    success: 'Acerto final pago.', invalidate: [[...HR]], onSuccess: () => setPaying(null),
  });
  const statuses = useMemo(() => [...new Set((terminations.data ?? []).map((t) => t.statusLabel ?? t.status ?? ''))].filter(Boolean), [terminations.data]);
  const rows = useMemo(() => (terminations.data ?? []).filter((t) => (!status || (t.statusLabel ?? t.status) === status)
    && (!from || (t.terminationDate ?? '') >= from) && (!to || (t.terminationDate ?? '') <= to)), [terminations.data, status, from, to]);

  const cols: Column<TerminationDTO>[] = [
    { key: 'id', header: 'ID' },
    { key: 'settlementNumber', header: 'Acerto' },
    { key: 'employeeName', header: 'Colaborador' },
    { key: 'terminationDate', header: 'Saída', render: (t) => fmtDate(t.terminationDate) },
    { key: 'reasonLabel', header: 'Motivo' },
    { key: 'noticeServed', header: 'Aviso prévio', render: (t) => (t.noticeServed ? 'Cumprido' : 'Não cumprido') },
    { key: 'totalEarnings', header: 'Ganhos', align: 'right', render: (t) => fmtMoney(t.totalEarnings) },
    { key: 'totalDeductions', header: 'Descontos', align: 'right', render: (t) => fmtMoney(t.totalDeductions) },
    { key: 'netAmount', header: 'Líquido', align: 'right', render: (t) => fmtMoney(t.netAmount) },
    { key: 'statusLabel', header: 'Estado', render: (t) => <Badge tone={t.paymentDate ? 'green' : 'amber'}>{t.statusLabel ?? t.status}</Badge> },
    {
      key: 'actions', header: '', align: 'right', sortable: false, render: (t) => (
        <RowMenu items={[
          { label: 'Acerto PDF', onClick: () => printer.print('TERMINATION_SETTLEMENT', t.id!, `Acerto final ${t.settlementNumber ?? ''}`, () => hrExpensesApi.renderSettlement(t.id!)) },
          { label: 'Certificado de trabalho', onClick: () => printer.print('TERMINATION_CERTIFICATE', t.id!, `Certificado de trabalho ${t.settlementNumber ?? ''}`, () => hrExpensesApi.renderWorkCertificate(t.id!)) },
          { label: 'Pagar acerto', onClick: () => setPaying(t), hidden: !!t.paymentDate },
        ]} />
      ),
    },
  ];

  return (
    <>
      <DataTable columns={cols} rows={rows} loading={terminations.isLoading} searchPlaceholder="Colaborador ou acerto…"
        toolbar={<>
          <Select value={status} onChange={(e) => setStatus(e.target.value)} placeholder="Todos os estados" options={statuses.map((s) => ({ value: s, label: s }))} />
          <Input type="date" value={from} onChange={(e) => setFrom(e.target.value)} title="Saída desde" />
          <Input type="date" value={to} onChange={(e) => setTo(e.target.value)} title="Saída até" />
          <Button variant="success" icon={<HiOutlineUserMinus />} onClick={() => setCreateOpen(true)}>Cessar vínculo</Button>
        </>} />
      {printer.dialog}
      <TerminationModal open={createOpen} onClose={() => setCreateOpen(false)} />
      <ConfirmDialog open={!!paying} onClose={() => setPaying(null)} loading={pay.isPending} tone="primary" title="Pagar acerto final" confirmLabel="Pagar"
        message={`Pagar o acerto ${paying?.settlementNumber ?? ''} a ${paying?.employeeName ?? ''}, no valor de ${fmtMoney(paying?.netAmount)}?`}
        onConfirm={() => paying && pay.mutate(paying)} />
    </>
  );
}

function TerminationModal({ open, onClose }: { open: boolean; onClose: () => void }) {
  const employees = useEmployees();
  const [employeeId, setEmployeeId] = useState<number | ''>('');
  const [date, setDate] = useState(today());
  const [reason, setReason] = useState('INICIATIVA_TRABALHADOR');
  const [notice, setNotice] = useState(true);
  const [compensation, setCompensation] = useState('0');
  const [notes, setNotes] = useState('');
  const [preview, setPreview] = useState<TerminationDTO | null>(null);
  const [error, setError] = useState<string | null>(null);
  useEffect(() => {
    if (!open) return;
    setEmployeeId(''); setDate(today()); setReason('INICIATIVA_TRABALHADOR'); setNotice(true); setCompensation('0'); setNotes(''); setPreview(null); setError(null);
  }, [open]);
  const request = (): CreateTerminationRequest => ({
    employeeId: employeeId || null, terminationDate: date, reason, noticeServed: notice,
    compensationAmount: num(compensation) > 0 ? num(compensation) : null, notes: blank(notes),
  });
  const doPreview = useAction((req: CreateTerminationRequest) => hrExpensesApi.previewTermination(req), { onSuccess: setPreview });
  const terminate = useAction((req: CreateTerminationRequest) => hrExpensesApi.terminate(req), {
    success: () => `Cessação de ${preview?.employeeName ?? ''} registada; o acerto fica por pagar até ser liquidado.`,
    invalidate: [[...HR]], onSuccess: onClose,
  });
  const net = preview?.netAmount ?? 0;

  return (
    <Modal open={open} onClose={onClose} title={preview ? 'Acerto final & cessação' : 'Cessar vínculo'} size="lg"
      footer={preview
        ? <><Button variant="outline" onClick={() => setPreview(null)}>Voltar</Button><Button variant="danger" loading={terminate.isPending} onClick={() => terminate.mutate(request())}>Confirmar cessação</Button></>
        : <><Button variant="outline" onClick={onClose}>Cancelar</Button><Button loading={doPreview.isPending} onClick={() => {
          if (!employeeId) return setError('Seleccione o colaborador.');
          setError(null); doPreview.mutate(request());
        }}>Apurar acerto</Button></>}>
      {!preview ? (
        <>
          <p className="mb-3 text-sm text-muted">A compensação por cessação é introduzida por si: a fórmula é legal, varia com o motivo e a antiguidade, e não é o sistema que a decide.</p>
          <FormGrid>
            <EmployeeSelect employees={employees.data ?? []} value={employeeId} onChange={setEmployeeId} />
            <Input label="Data de saída" type="date" value={date} onChange={(e) => setDate(e.target.value)} />
            <Select label="Motivo" value={reason} onChange={(e) => setReason(e.target.value)} options={REASONS} />
            <Input label="Compensação (0 = nenhuma)" inputMode="decimal" value={compensation} onChange={(e) => setCompensation(e.target.value)} />
            <Input label="Observações" value={notes} onChange={(e) => setNotes(e.target.value)} />
            <div className="flex items-end pb-2"><Checkbox label="Aviso prévio cumprido" checked={notice} onChange={setNotice} /></div>
          </FormGrid>
          <FormError error={error} />
        </>
      ) : (
        <div className="space-y-3 text-sm">
          <p className="text-muted">Conferência prévia dos proporcionais apurados.</p>
          <p><b>{preview.employeeName}</b> — saída a {fmtDate(preview.terminationDate)}</p>
          <ul className="space-y-1">
            {preview.lines?.map((l, i) => (
              <li key={i} className="flex justify-between border-b border-dashed border-hairline py-1">
                <span>{l.earning ? '+ ' : '− '}{l.description}</span><span className={l.earning ? '' : 'text-red-600'}>{fmtMoney(l.amount)}</span>
              </li>
            ))}
          </ul>
          <p className="font-semibold">{net < 0 ? 'Saldo a favor da empresa: ' : 'Líquido a receber: '}{fmtMoney(Math.abs(net))}</p>
          {(preview.warnings?.length ?? 0) > 0 && (
            <div className="rounded-lg bg-amber-50 p-3 text-amber-800 dark:bg-amber-950/30 dark:text-amber-200">
              <b>Atenção:</b>
              <ul className="list-disc pl-5">{preview.warnings?.map((w, i) => <li key={i}>{w}</li>)}</ul>
            </div>
          )}
          <p className="font-semibold text-red-600">Aviso: a cessação contratual é irreversível.</p>
        </div>
      )}
    </Modal>
  );
}
