/** Separador Recibos de Salário — HRPanel.buildPayslipsTab + HRPayslipFormDialog + HRPayrollActions + HRBonusActions (13.º mês). */
import { useEffect, useMemo, useState } from 'react';
import { HiOutlinePlus, HiOutlineCalculator, HiOutlineArrowDownTray } from 'react-icons/hi2';
import { Button, ConfirmDialog, DataTable, FormGrid, Input, Modal, ReasonDialog, Select, StatusBadge, Textarea, type Column } from '@/components/ui';
import { useAction, useApi } from '@/hooks/api';
import { useSelfApproval } from '@/hooks/useAccess';
import { hrPayrollApi } from '@/api/modules/hrPayroll';
import { fmtDate, fmtMoney } from '@/lib/format';
import type { BankPaymentFileDTO, CreatePayslipRequest, PayrollRunDTO, PayslipDTO, ThirteenthMonthDTO } from '@/contracts/generated';
import { FormError, HR, K, PeriodDialog, RowMenu, YearMonthFields, blank, exportCsv, num, period, plural, useEmployees, useSensitivePrint } from './shared';

const STATUSES = [{ value: 'DRAFT', label: 'Rascunho' }, { value: 'APPROVED', label: 'Aprovado' }, { value: 'PAID', label: 'Pago' }, { value: 'CANCELLED', label: 'Cancelado' }];
type PeriodAction = 'process' | 'close' | 'reopen' | 'bank' | null;

export default function PayslipsTab() {
  const payslips = useApi([...K.payslips], hrPayrollApi.getAllPayslips);
  const [statusFilter, setStatusFilter] = useState('');
  const [from, setFrom] = useState('');
  const [to, setTo] = useState('');
  const [createOpen, setCreateOpen] = useState(false);
  const [approving, setApproving] = useState<PayslipDTO | null>(null);
  const [paying, setPaying] = useState<PayslipDTO | null>(null);
  const [cancelling, setCancelling] = useState<PayslipDTO | null>(null);
  const [periodAction, setPeriodAction] = useState<PeriodAction>(null);
  const [reopenPeriod, setReopenPeriod] = useState<{ year: number; month: number } | null>(null);
  const [runResult, setRunResult] = useState<PayrollRunDTO | null>(null);
  const [bankFile, setBankFile] = useState<BankPaymentFileDTO | null>(null);
  const [thirteenthOpen, setThirteenthOpen] = useState(false);
  const printer = useSensitivePrint();
  const selfApproval = useSelfApproval();

  const approve = useAction((p: PayslipDTO) => hrPayrollApi.approvePayslip(p.id!), {
    success: (r) => `Recibo ${r?.payslipNumber ?? ''} aprovado.`, invalidate: [[...HR]], onSuccess: () => setApproving(null),
  });
  const cancel = useAction((p: PayslipDTO) => hrPayrollApi.cancelPayslip(p.id!), {
    success: (r) => `Recibo ${r?.payslipNumber ?? ''} anulado; o mês fica livre para um recibo novo.`, invalidate: [[...HR]], onSuccess: () => setCancelling(null),
  });
  const process = useAction(({ year, month }: { year: number; month: number }) => hrPayrollApi.processMonthlyPayroll(year, month), {
    invalidate: [[...HR]], onSuccess: (r) => { setPeriodAction(null); setRunResult(r); },
  });
  const close = useAction(({ year, month }: { year: number; month: number }) => hrPayrollApi.closePayrollPeriod(year, month), {
    success: (d) => `Folha de ${period(d.month, d.year)} fechada; emitir recibos nesse mês passa a exigir reabertura.`,
    invalidate: [[...HR]], onSuccess: () => setPeriodAction(null),
  });
  const reopen = useAction(({ year, month, reason }: { year: number; month: number; reason: string }) => hrPayrollApi.reopenPayrollPeriod(year, month, reason), {
    success: (d) => `Folha de ${period(d.month, d.year)} reaberta.`, invalidate: [[...HR]], onSuccess: () => setReopenPeriod(null),
  });
  const bank = useAction(({ year, month }: { year: number; month: number }) => hrPayrollApi.getBankPaymentFile(year, month), {
    onSuccess: (f) => { setPeriodAction(null); setBankFile(f); },
  });

  const rows = useMemo(() => (payslips.data ?? []).filter((p) =>
    (!statusFilter || p.status?.toUpperCase() === statusFilter)
    && (!from || (p.paymentDate ?? '') >= from) && (!to || (p.paymentDate ?? '9999') <= to)), [payslips.data, statusFilter, from, to]);

  const print = (p: PayslipDTO) => printer.print('PAYSLIP', p.id!, `Recibo de salário ${p.payslipNumber ?? ''}`, () => hrPayrollApi.renderPayslip(p.id!));
  const cols: Column<PayslipDTO>[] = [
    { key: 'payslipNumber', header: 'Nº recibo' },
    { key: 'employeeName', header: 'Colaborador' },
    { key: 'period', header: 'Período', value: (p) => `${p.year}-${String(p.month).padStart(2, '0')}`, render: (p) => period(p.month, p.year) },
    { key: 'grossPay', header: 'Bruto', align: 'right', render: (p) => fmtMoney(p.grossPay) },
    { key: 'totalDeductions', header: 'Descontos', align: 'right', render: (p) => fmtMoney(p.totalDeductions) },
    { key: 'netPay', header: 'Líquido', align: 'right', render: (p) => fmtMoney(p.netPay) },
    { key: 'status', header: 'Estado', render: (p) => <StatusBadge status={p.status} /> },
    { key: 'paymentDate', header: 'Data pagamento', render: (p) => fmtDate(p.paymentDate) },
    {
      key: 'actions', header: '', align: 'right', sortable: false, render: (p) => (
        <RowMenu items={[
          { label: 'Imprimir PDF', onClick: () => print(p) },
          { label: 'Aprovar recibo', onClick: () => setApproving(p), hidden: p.status !== 'DRAFT', disabledReason: selfApproval(p.createdBy) },
          { label: 'Marcar pago', onClick: () => setPaying(p), hidden: p.status === 'PAID' || p.status === 'CANCELLED' },
          { label: 'Anular recibo', onClick: () => setCancelling(p), hidden: p.status === 'PAID' || p.status === 'CANCELLED' },
        ]} />
      ),
    },
  ];

  const exportList = () => exportCsv('recibos-salario.csv', ['Nº Recibo', 'Colaborador', 'Período', 'Bruto', 'Descontos', 'Líquido', 'Estado', 'Data Pagamento'],
    rows.map((p) => [p.payslipNumber, p.employeeName, period(p.month, p.year), p.grossPay, p.totalDeductions, p.netPay, p.status, p.paymentDate]));

  const periodTitles: Record<Exclude<PeriodAction, null>, string> = {
    process: 'Processar folha salarial', close: 'Fechar mês da folha', reopen: 'Reabrir mês da folha', bank: 'Ficheiro de pagamento',
  };

  return (
    <>
      <DataTable columns={cols} rows={rows} loading={payslips.isLoading} searchPlaceholder="Nº recibo, colaborador ou período…"
        toolbar={<>
          <Select value={statusFilter} onChange={(e) => setStatusFilter(e.target.value)} placeholder="Todos os estados" options={STATUSES} />
          <Input type="date" value={from} onChange={(e) => setFrom(e.target.value)} title="Data de pagamento desde" />
          <Input type="date" value={to} onChange={(e) => setTo(e.target.value)} title="Data de pagamento até" />
          <RowMenu label="Documentos & processo" items={[
            { label: 'Exportar lista (CSV)', icon: <HiOutlineArrowDownTray />, onClick: exportList },
            { label: 'Ficheiro de pagamento', onClick: () => setPeriodAction('bank') },
            { label: 'Processar mês', icon: <HiOutlineCalculator />, onClick: () => setPeriodAction('process') },
          ]} />
          <RowMenu label="Folha salarial" items={[
            { label: '13.º mês', onClick: () => setThirteenthOpen(true) },
            { label: 'Fechar mês', onClick: () => setPeriodAction('close') },
            { label: 'Reabrir mês', onClick: () => setPeriodAction('reopen') },
          ]} />
          <Button variant="success" icon={<HiOutlinePlus />} onClick={() => setCreateOpen(true)}>Gerar recibo</Button>
        </>} />
      {printer.dialog}

      <CreatePayslipModal open={createOpen} onClose={() => setCreateOpen(false)} />
      <PayPayslipModal payslip={paying} onClose={() => setPaying(null)} />
      <ThirteenthMonthModal open={thirteenthOpen} onClose={() => setThirteenthOpen(false)} />

      <ConfirmDialog open={!!approving} onClose={() => setApproving(null)} loading={approve.isPending} tone="primary" title="Aprovar recibo" confirmLabel="Aprovar"
        message={`Aprovar o recibo ${approving?.payslipNumber ?? ''} de ${approving?.employeeName ?? ''}? Líquido a pagar: ${fmtMoney(approving?.netPay)}`}
        onConfirm={() => approving && approve.mutate(approving)} />

      <ConfirmDialog open={!!cancelling} onClose={() => setCancelling(null)} loading={cancel.isPending} title="Anular recibo" confirmLabel="Anular"
        message={`Anular o recibo ${cancelling?.payslipNumber ?? ''} de ${cancelling?.employeeName ?? ''} (${cancelling ? period(cancelling.month, cancelling.year) : ''})? Deixa de poder ser pago, e o mês fica livre para emitir um recibo novo. Os descontos, prémios e devoluções de IRPS que tinha voltam para o recibo seguinte. Um recibo já pago não se anula.`}
        onConfirm={() => cancelling && cancel.mutate(cancelling)} />

      <PeriodDialog open={!!periodAction} title={periodAction ? periodTitles[periodAction] : ''} onClose={() => setPeriodAction(null)}
        confirmLabel={periodAction === 'process' ? 'Processar' : 'Continuar'} loading={process.isPending || close.isPending || bank.isPending}
        onConfirm={(year, month) => {
          if (periodAction === 'process') process.mutate({ year, month });
          else if (periodAction === 'close') close.mutate({ year, month });
          else if (periodAction === 'bank') bank.mutate({ year, month });
          else if (periodAction === 'reopen') { setPeriodAction(null); setReopenPeriod({ year, month }); }
        }}>
        {periodAction === 'process' && <p className="text-sm text-muted">Gera os recibos de todos os colaboradores activos do período.</p>}
      </PeriodDialog>
      <ReasonDialog open={!!reopenPeriod} title={`Reabrir folha de ${reopenPeriod ? period(reopenPeriod.month, reopenPeriod.year) : ''}`} label="Motivo da reabertura"
        confirmLabel="Reabrir" loading={reopen.isPending} onClose={() => setReopenPeriod(null)}
        onConfirm={(reason) => reopenPeriod && reopen.mutate({ ...reopenPeriod, reason })} />

      <Modal open={!!runResult} onClose={() => setRunResult(null)} title="Folha salarial processada" footer={<Button onClick={() => setRunResult(null)}>Fechar</Button>}>
        <p className="text-sm">{runResult?.generated?.length ?? 0} recibo(s) processado(s).</p>
        {(runResult?.skipped?.length ?? 0) > 0 && (
          <div className="mt-3 text-sm">
            <p className="font-medium">{runResult?.skipped?.length} colaborador(es) não processado(s):</p>
            <ul className="mt-1 list-disc pl-5">{runResult?.skipped?.map((s, i) => <li key={i}>{s.employeeName} — {s.reason}</li>)}</ul>
          </div>
        )}
      </Modal>

      <Modal open={!!bankFile} onClose={() => setBankFile(null)} size="lg"
        title={bankFile ? `Pagamento ${period(bankFile.month, bankFile.year)} — ${plural(bankFile.paymentCount, 'pagamento', 'pagamentos')}, total ${fmtMoney(bankFile.totalAmount)}` : ''}
        footer={<>
          <Button variant="outline" onClick={() => setBankFile(null)}>Fechar</Button>
          <Button icon={<HiOutlineArrowDownTray />} onClick={() => {
            if (!bankFile) return;
            const url = URL.createObjectURL(new Blob([bankFile.csv ?? ''], { type: 'text/csv;charset=utf-8' }));
            const a = document.createElement('a'); a.href = url; a.download = `pagamento-salarios-${bankFile.year}-${String(bankFile.month).padStart(2, '0')}.csv`; a.click();
            setTimeout(() => URL.revokeObjectURL(url), 10_000);
          }}>Descarregar CSV</Button>
        </>}>
        <Textarea readOnly className="min-h-[300px] font-mono text-xs" value={(bankFile?.csv ?? '') + ((bankFile?.missingAccount?.length ?? 0) > 0
          ? `\n--- SEM CONTA BANCÁRIA (ficam de fora do ficheiro) ---\n${bankFile?.missingAccount?.join('\n')}` : '')} />
      </Modal>
    </>
  );
}

function CreatePayslipModal({ open, onClose }: { open: boolean; onClose: () => void }) {
  const employees = useEmployees();
  const now = new Date();
  const blankForm = () => ({ employeeId: '', year: now.getFullYear(), month: now.getMonth() + 1, allowances: '0', overtime: '0', overtimeReason: '', other: '0', notes: '' });
  const [f, setF] = useState(blankForm);
  const [error, setError] = useState<string | null>(null);
  // eslint-disable-next-line react-hooks/exhaustive-deps
  useEffect(() => { if (open) { setF(blankForm()); setError(null); } }, [open]);
  const emp = (employees.data ?? []).find((e) => String(e.id) === f.employeeId);
  const save = useAction((req: CreatePayslipRequest) => hrPayrollApi.createPayslip(req), {
    success: (p) => `Recibo ${p?.payslipNumber ?? ''} de ${emp?.name ?? ''} gerado.`, invalidate: [[...HR]], onSuccess: onClose,
  });
  const submit = () => {
    if (!f.employeeId) return setError('Seleccione o colaborador.');
    save.mutate({
      employeeId: Number(f.employeeId), year: f.year, month: f.month, allowances: num(f.allowances), overtime: num(f.overtime),
      irpsDeduction: 0, inssDeduction: 0, otherDeductions: num(f.other), notes: blank(f.notes), overtimeOverrideReason: blank(f.overtimeReason),
    });
  };
  const set = (k: 'allowances' | 'overtime' | 'overtimeReason' | 'other' | 'notes' | 'employeeId') => (e: { target: { value: string } }) => setF({ ...f, [k]: e.target.value });
  return (
    <Modal open={open} onClose={onClose} title="Gerar recibo de salário"
      footer={<><Button variant="outline" onClick={onClose}>Cancelar</Button><Button loading={save.isPending} onClick={submit}>Gerar</Button></>}>
      {(employees.data?.length ?? 0) === 0 && !employees.isLoading ? <p className="text-sm text-amber-600">Registe colaboradores primeiro.</p> : (
        <div className="form-flow">
          <Select label="Colaborador" required value={f.employeeId} onChange={set('employeeId')} placeholder="Seleccione…"
            options={(employees.data ?? []).map((e) => ({ value: e.id!, label: `${e.name ?? ''} — ${e.department ?? ''}` }))} />
          <YearMonthFields year={f.year} month={f.month} onYear={(year) => setF({ ...f, year })} onMonth={(month) => setF({ ...f, month })} />
          <FormGrid>
            <Input label="Subsídios / abonos (MT)" inputMode="decimal" value={f.allowances} onChange={set('allowances')} />
            <Input label="Horas extras (MT)" inputMode="decimal" value={f.overtime} onChange={set('overtime')} />
            <Input label="Justificação (só se divergir do ponto)" value={f.overtimeReason} onChange={set('overtimeReason')} containerClassName="field-full" />
            <Input label="Outros descontos (MT)" inputMode="decimal" value={f.other} onChange={set('other')} />
            <Input label="IRPS / INSS" disabled value="Cálculo automático pela configuração fiscal vigente" />
            <Input label="Observações" value={f.notes} onChange={set('notes')} containerClassName="field-full" />
          </FormGrid>
        </div>
      )}
      <FormError error={error} />
    </Modal>
  );
}

/** PayslipPaymentAccountDialog: escolher a conta de tesouraria (banco preferido) de onde sai o líquido. */
function PayPayslipModal({ payslip, onClose }: { payslip: PayslipDTO | null; onClose: () => void }) {
  const accounts = useApi(['hr', 'treasury-accounts'], hrPayrollApi.treasuryAccounts, { enabled: !!payslip });
  const [accountId, setAccountId] = useState('');
  useEffect(() => {
    const list = accounts.data ?? [];
    if (!payslip || !list.length) return;
    setAccountId(String((list.find((a) => a.accountType === 'BANK') ?? list[0]).id));
  }, [payslip, accounts.data]);
  const pay = useAction(() => hrPayrollApi.markPayslipPaid(payslip!.id!, Number(accountId)), {
    success: `Recibo ${payslip?.payslipNumber ?? ''} de ${payslip?.employeeName ?? ''} marcado como pago.`, invalidate: [[...HR]], onSuccess: onClose,
  });
  const none = !accounts.isLoading && (accounts.data?.length ?? 0) === 0;
  return (
    <Modal open={!!payslip} onClose={onClose} title="Pagar salário" size="sm"
      footer={<><Button variant="outline" onClick={onClose}>Cancelar</Button><Button variant="success" disabled={!accountId || none} loading={pay.isPending} onClick={() => pay.mutate()}>Pagar</Button></>}>
      <p className="mb-3 text-sm text-muted">Recibo {payslip?.payslipNumber} — {payslip?.employeeName}: líquido {fmtMoney(payslip?.netPay)}</p>
      {none ? <p className="text-sm text-amber-600">Registe uma conta de tesouraria antes de pagar salários.</p> : (
        <Select label="Pagar a partir de" value={accountId} onChange={(e) => setAccountId(e.target.value)}
          options={(accounts.data ?? []).map((a) => ({ value: a.id!, label: `${a.name ?? ''} ${a.accountType === 'BANK' ? '(banco)' : '(caixa)'}` }))} />
      )}
    </Modal>
  );
}

function ThirteenthMonthModal({ open, onClose }: { open: boolean; onClose: () => void }) {
  const [year, setYear] = useState(new Date().getFullYear());
  const [dto, setDto] = useState<ThirteenthMonthDTO | null>(null);
  const [confirming, setConfirming] = useState(false);
  useEffect(() => { if (open) { setDto(null); setConfirming(false); setYear(new Date().getFullYear()); } }, [open]);
  const compute = useAction((y: number) => hrPayrollApi.getThirteenthMonth(y), { onSuccess: setDto });
  const pay = useAction((y: number) => hrPayrollApi.payThirteenthMonth(y), {
    success: (p) => `13.º mês pago a ${plural(p.lines?.length ?? 0, 'colaborador', 'colaboradores')} · ${fmtMoney(p.total)}.`,
    invalidate: [[...HR]], onSuccess: onClose,
  });
  const lines = dto?.lines ?? [];
  return (
    <>
      <Modal open={open && !confirming} onClose={onClose} title={dto ? `13.º mês — ${dto.year}` : 'Apurar 13.º mês'} size={dto ? 'lg' : 'sm'}
        footer={<>
          <Button variant="outline" onClick={onClose}>Cancelar</Button>
          {!dto ? <Button loading={compute.isPending} onClick={() => compute.mutate(year)}>Apurar</Button>
            : <Button disabled={!lines.length} onClick={() => setConfirming(true)}>Pagar</Button>}
        </>}>
        {!dto ? (
          <>
            <p className="mb-3 text-sm text-muted">Cálculo proporcional devolvido pelo servidor.</p>
            <YearMonthFields year={year} onYear={setYear} withMonth={false} />
          </>
        ) : (
          <div className="space-y-3">
            <p className="text-sm text-muted">Confirme apenas depois de rever o apuramento.</p>
            <DataTable search={false} rows={lines} rowKey={(l) => l.employeeId ?? 0} columns={[
              { key: 'employeeNumber', header: 'Nº' },
              { key: 'employeeName', header: 'Colaborador' },
              { key: 'monthsWorked', header: 'Meses', align: 'right' },
              { key: 'baseSalary', header: 'Salário base', align: 'right', render: (l) => fmtMoney(l.baseSalary) },
              { key: 'amount', header: '13.º mês', align: 'right', render: (l) => fmtMoney(l.amount) },
            ]} empty={<p className="py-6 text-center text-sm text-muted">Não existem valores apurados neste ano.</p>} />
            <p className="text-sm font-semibold">Total apurado: {fmtMoney(dto.total)} · {plural(lines.length, 'colaborador', 'colaboradores')}</p>
          </div>
        )}
      </Modal>
      <ConfirmDialog open={open && confirming} onClose={() => setConfirming(false)} loading={pay.isPending} tone="primary" title="Confirmar pagamento" confirmLabel="Pagar"
        message={`Pagar ${fmtMoney(dto?.total)} de 13.º mês a ${plural(lines.length, 'colaborador', 'colaboradores')}?`}
        onConfirm={() => dto && pay.mutate(dto.year)} />
    </>
  );
}
