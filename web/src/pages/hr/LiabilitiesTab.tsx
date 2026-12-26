/** Separador Retenções — HRLiabilitiesPanel + HRLiabilitiesOperationsCoordinator + HrLiabilityDeliveryDialog + HrPolicyConfigDialog. */
import { useEffect, useMemo, useState } from 'react';
import { Badge, Button, DataTable, FormGrid, Input, Modal, Select, type Column, FilterBar } from '@/components/ui';
import { useAction, useApi } from '@/hooks/api';
import { hrPayrollApi } from '@/api/modules/hrPayroll';
import { hrExpensesApi } from '@/api/modules/hrExpenses';
import { fmtDate, fmtMoney, today } from '@/lib/format';
import type { PayrollCostDTO, PayrollLiabilityDTO, SaveHrPolicyConfigRequest } from '@/contracts/generated';
import { HR, K, MONTHS, RowMenu, blank, period } from './shared';
import IrpsRegularizationPanel from './IrpsRegularizationPanel';

const dueLabel = (l: PayrollLiabilityDTO) => (!l.dueDate ? 'Prazo por configurar' : `${fmtDate(l.dueDate)}${l.overdue ? ' (em atraso)' : ''}`);

export default function LiabilitiesTab() {
  const liabilities = useApi([...K.liabilities], hrPayrollApi.getPayrollLiabilities);
  const now = new Date();
  const [year, setYear] = useState(now.getFullYear());
  const [month, setMonth] = useState(now.getMonth() + 1);
  const [status, setStatus] = useState('');
  const [delivering, setDelivering] = useState<PayrollLiabilityDTO | null>(null);
  const [reference, setReference] = useState('');
  const [policyOpen, setPolicyOpen] = useState(false);
  const [cost, setCost] = useState<PayrollCostDTO | null>(null);

  const accrue = useAction(() => hrPayrollApi.accruePayrollLiabilities(year, month), {
    success: (r) => `Retenções de ${period(month, year)} apuradas (${r?.length ?? 0}).`, invalidate: [[...K.liabilities]],
  });
  const loadCost = useAction(() => hrPayrollApi.getPayrollCost(year, month), { onSuccess: setCost });
  const deliver = useAction(() => hrPayrollApi.deliverPayrollLiability(delivering!.id!, reference), {
    success: 'Entrega da retenção registada.', invalidate: [[...K.liabilities]], onSuccess: () => setDelivering(null),
  });

  const rows = useMemo(() => (liabilities.data ?? []).filter((l) => !status || l.status === status), [liabilities.data, status]);
  const cols: Column<PayrollLiabilityDTO>[] = [
    { key: 'id', header: 'ID' },
    { key: 'period', header: 'Período', value: (l) => `${l.year}-${String(l.month).padStart(2, '0')}`, render: (l) => period(l.month, l.year) },
    { key: 'liabilityTypeLabel', header: 'Retenção' },
    { key: 'amount', header: 'Valor', align: 'right', render: (l) => fmtMoney(l.amount) },
    { key: 'dueDate', header: 'Prazo', render: (l) => <span className={l.overdue ? 'text-red-600' : ''}>{dueLabel(l)}</span> },
    { key: 'statusLabel', header: 'Estado', render: (l) => <Badge tone={l.status === 'POR_ENTREGAR' ? (l.overdue ? 'red' : 'amber') : 'green'}>{l.statusLabel ?? l.status}</Badge> },
    { key: 'deliveredBy', header: 'Entregue por' },
    { key: 'paymentReference', header: 'Referência' },
    {
      key: 'actions', header: '', align: 'right', sortable: false,
      render: (l) => (l.status === 'POR_ENTREGAR' ? <Button size="xs" variant="outline" onClick={() => { setReference(''); setDelivering(l); }}>Marcar entregue</Button> : null),
    },
  ];

  return (
    <>
      <DataTable columns={cols} rows={rows} loading={liabilities.isLoading} searchPlaceholder="Retenção ou período…"
        toolbar={<>
          <Select value={status} onChange={(e) => setStatus(e.target.value)} placeholder="Todos os estados"
            options={[{ value: 'POR_ENTREGAR', label: 'Por entregar' }, { value: 'ENTREGUE', label: 'Entregue' }]} />
          <RowMenu label="Apuramento" items={[
            { label: `Apurar período (${period(month, year)})`, onClick: () => accrue.mutate() },
            { label: 'Valores legais', onClick: () => setPolicyOpen(true) },
          ]} />
        </>} />
      <FilterBar className="card mt-3 p-3 text-sm">
        <Input label="Ano" type="number" className="w-24" min={2000} max={2100} value={year} onChange={(e) => setYear(Number(e.target.value))} />
        <Select label="Mês" value={month} onChange={(e) => setMonth(Number(e.target.value))} options={MONTHS.map((m, i) => ({ value: i + 1, label: m }))} />
        <Button variant="outline" loading={loadCost.isPending} onClick={() => loadCost.mutate()}>Custo do mês</Button>
        <span className="pb-2 text-slate-600 dark:text-slate-300">
          {cost
            ? `Custo total ${period(cost.month, cost.year)}: ${fmtMoney(cost.totalCost)} (ilíquido ${fmtMoney(cost.grossPay)} + INSS patronal ${fmtMoney(cost.employerInss)}) · líquido pago ${fmtMoney(cost.netPay)}`
            : 'Custo total do trabalhador: —'}
        </span>
      </FilterBar>
      {cost && (cost.lines?.length ?? 0) > 0 && (
        <div className="mt-3">
          <DataTable search={false} rows={cost.lines} rowKey={(l) => l.employeeId ?? 0} columns={[
            { key: 'employeeNumber', header: 'Nº' },
            { key: 'employeeName', header: 'Colaborador' },
            { key: 'grossPay', header: 'Ilíquido', align: 'right', render: (l) => fmtMoney(l.grossPay) },
            { key: 'employerInss', header: 'INSS patronal', align: 'right', render: (l) => fmtMoney(l.employerInss) },
            { key: 'totalCost', header: 'Custo total', align: 'right', render: (l) => fmtMoney(l.totalCost) },
            { key: 'netPay', header: 'Líquido', align: 'right', render: (l) => fmtMoney(l.netPay) },
          ]} />
        </div>
      )}

      <Modal open={!!delivering} onClose={() => setDelivering(null)} title="Entregar retenção" size="sm"
        footer={<><Button variant="outline" onClick={() => setDelivering(null)}>Cancelar</Button><Button loading={deliver.isPending} onClick={() => deliver.mutate()}>Entregar</Button></>}>
        <p className="mb-3 text-sm text-muted">Confirmação de entrega de retenção ao Estado.</p>
        <p className="mb-3 text-sm"><b>Retenção:</b> {delivering?.liabilityTypeLabel}<br /><b>Período:</b> {delivering ? period(delivering.month, delivering.year) : ''} · <b>Valor:</b> {fmtMoney(delivering?.amount)}</p>
        <Input label="Referência do pagamento (opcional)" value={reference} onChange={(e) => setReference(e.target.value)} />
      </Modal>
      <PolicyModal open={policyOpen} onClose={() => setPolicyOpen(false)} />
      <IrpsRegularizationPanel />
    </>
  );
}

const POLICY_FIELDS: Array<[keyof SaveHrPolicyConfigRequest, string, number]> = [
  ['vacationDaysYear1', 'Férias — 1.º ano (0 = por confirmar)', 365],
  ['vacationDaysYear2', 'Férias — 2.º ano', 365],
  ['vacationDaysYear3Plus', 'Férias — 3.º ano em diante', 365],
  ['irpsDeliveryDay', 'IRPS: dia de entrega do mês seguinte', 31],
  ['inssDeliveryDay', 'INSS: dia de entrega do mês seguinte', 31],
  ['noticeDaysEmployee', 'Aviso prévio — trabalhador (dias)', 365],
  ['noticeDaysEmployer', 'Aviso prévio — empregador (dias)', 365],
];

function PolicyModal({ open, onClose }: { open: boolean; onClose: () => void }) {
  const policies = useApi([...HR, 'policies'], hrExpensesApi.getHrPolicies, { enabled: open });
  const [name, setName] = useState('');
  const [from, setFrom] = useState('');
  const [basis, setBasis] = useState('');
  const [values, setValues] = useState<Record<string, number>>({});
  useEffect(() => {
    if (!open || policies.isLoading) return;
    const c = (policies.data ?? []).find((p) => p.active);
    setName(c?.name ?? 'Valores legais');
    setFrom(`${today().slice(0, 4)}-01-01`);
    setBasis(c?.legalBasis ?? '');
    setValues(Object.fromEntries(POLICY_FIELDS.map(([k]) => [k, (c?.[k as keyof typeof c] as number | null | undefined) ?? 0])));
  }, [open, policies.isLoading, policies.data]);
  const v = (k: string) => (values[k] > 0 ? values[k] : null);
  const save = useAction((req: SaveHrPolicyConfigRequest) => hrExpensesApi.createHrPolicy(req), {
    success: () => `Valores legais «${name.trim()}» gravados; as retenções passam a ter prazo a partir do próximo apuramento.`,
    invalidate: [[...HR]], onSuccess: onClose,
  });
  return (
    <Modal open={open} onClose={onClose} title="Valores legais de RH" size="lg"
      footer={<><Button variant="outline" onClick={onClose}>Cancelar</Button>
        <Button loading={save.isPending} onClick={() => save.mutate({
          name: name.trim(), effectiveFrom: from || null, effectiveTo: null,
          vacationDaysYear1: v('vacationDaysYear1'), vacationDaysYear2: v('vacationDaysYear2'), vacationDaysYear3Plus: v('vacationDaysYear3Plus'),
          irpsDeliveryDay: v('irpsDeliveryDay'), inssDeliveryDay: v('inssDeliveryDay'),
          noticeDaysEmployee: v('noticeDaysEmployee'), noticeDaysEmployer: v('noticeDaysEmployer'), legalBasis: blank(basis),
        })}>Guardar</Button></>}>
      <p className="mb-3 text-sm text-muted">Confirme estes valores com o contabilista. O que ficar a zero é tratado como não configurado — e o sistema di-lo em vez de adivinhar.</p>
      <FormGrid>
        <Input label="Nome" value={name} onChange={(e) => setName(e.target.value)} />
        <Input label="Vigora a partir de" type="date" value={from} onChange={(e) => setFrom(e.target.value)} />
        {POLICY_FIELDS.map(([k, label, max]) => (
          <Input key={k} label={label} type="number" min={0} max={max} value={values[k] ?? 0}
            onChange={(e) => setValues({ ...values, [k]: Math.max(0, Math.min(max, Number(e.target.value) || 0)) })} />
        ))}
        <Input label="Base legal" value={basis} onChange={(e) => setBasis(e.target.value)} />
      </FormGrid>
    </Modal>
  );
}
