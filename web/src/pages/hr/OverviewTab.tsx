/** Visão Geral de RH — HROverviewTabPanel + HROverviewMetricsCoordinator. */
import { HiOutlineUsers, HiOutlineBanknotes, HiOutlineBuildingLibrary, HiOutlineSun, HiOutlineUserMinus, HiOutlineReceiptRefund } from 'react-icons/hi2';
import { KpiCard, KpiGrid, Loading } from '@/components/ui';
import { useApi } from '@/hooks/api';
import { fmtMoney } from '@/lib/format';
import { hrPayrollApi } from '@/api/modules/hrPayroll';
import { hrTimeSheetApi } from '@/api/modules/hrTimeSheet';
import { hrExpensesApi } from '@/api/modules/hrExpenses';
import { BarChart, K, days, plural, useEmployees } from './shared';

const sum = (xs: Array<number | null | undefined>) => xs.reduce<number>((a, b) => a + (b ?? 0), 0);

export default function OverviewTab() {
  const employees = useEmployees();
  const payslips = useApi([...K.payslips], hrPayrollApi.getAllPayslips);
  const absences = useApi([...K.absences], hrTimeSheetApi.getAllAbsences);
  const vacations = useApi([...K.vacations], hrTimeSheetApi.getAllVacations);
  const expenses = useApi([...K.expenses], hrExpensesApi.getAllExpenses);

  if (employees.isLoading || payslips.isLoading) return <Loading />;

  const now = new Date();
  const year = now.getFullYear(), month = now.getMonth() + 1;
  const emps = employees.data ?? [];
  const active = emps.filter((e) => e.status?.toUpperCase() === 'ACTIVE');
  const slips = (payslips.data ?? []).filter((p) => p.status?.toUpperCase() !== 'CANCELLED');
  const monthSlips = slips.filter((p) => p.year === year && p.month === month);
  const net = sum(monthSlips.map((p) => p.netPay));
  const gross = sum(monthSlips.map((p) => p.grossPay));
  const inss = sum(monthSlips.map((p) => p.employerInss));
  const retained = sum(monthSlips.map((p) => (p.irpsDeduction ?? 0) + (p.inssDeduction ?? 0)));

  const pendingVac = (vacations.data ?? []).filter((v) => v.status?.toUpperCase() === 'PENDING');
  const first = `${year}-${String(month).padStart(2, '0')}-01`;
  const last = `${year}-${String(month).padStart(2, '0')}-${String(new Date(year, month, 0).getDate()).padStart(2, '0')}`;
  const monthAbs = (absences.data ?? []).filter((a) => a.startDate && a.endDate && a.startDate <= last && a.endDate >= first);
  const unjustified = sum(monthAbs.filter((a) => a.absenceType === 'UNJUSTIFIED').map((a) => a.totalDays));
  const pendingExp = (expenses.data ?? []).filter((c) => c.status === 'PENDING_APPROVAL');

  const byMonth = new Map<string, number>();
  for (const p of slips) {
    const k = `${p.year}-${String(p.month).padStart(2, '0')}`;
    byMonth.set(k, (byMonth.get(k) ?? 0) + (p.netPay ?? 0));
  }
  const payrollChart = [...byMonth.keys()].sort().slice(-6).map((k) => ({ label: `${k.slice(5)}/${k.slice(2, 4)}`, value: byMonth.get(k)! }));
  const byDept = new Map<string, number>();
  for (const e of active) {
    const d = e.department?.trim() || '—';
    byDept.set(d, (byDept.get(d) ?? 0) + 1);
  }
  const deptChart = [...byDept.entries()].sort((a, b) => b[1] - a[1]).slice(0, 5).map(([label, value]) => ({ label, value }));

  return (
    <div className="space-y-5">
      <KpiGrid className="mb-0">
        <KpiCard label={'Colabora\u00addores activos'} value={active.length} hint={`de ${emps.length} no quadro`} icon={<HiOutlineUsers />} tone="blue" />
        <KpiCard label="Massa salarial (mês)" value={fmtMoney(net)} hint={`Bruto: ${fmtMoney(gross)} · ${plural(monthSlips.length, 'recibo', 'recibos')}`} icon={<HiOutlineBanknotes />} tone="slate" />
        <KpiCard label="INSS patronal (mês)" value={fmtMoney(inss)} hint={`IRPS+INSS retido: ${fmtMoney(retained)}`} icon={<HiOutlineBuildingLibrary />} tone="green" />
        <KpiCard label="Férias pendentes" value={pendingVac.length} hint={`${days(sum(pendingVac.map((v) => v.totalDays)))} por decidir`} icon={<HiOutlineSun />} tone="amber" />
        <KpiCard label="Faltas (mês)" value={monthAbs.length} hint={`${days(unjustified)} ${unjustified === 1 ? 'não justificado' : 'não justificados'}`} icon={<HiOutlineUserMinus />} tone="red" />
        <KpiCard label="Despesas pendentes" value={pendingExp.length} hint={`${fmtMoney(sum(pendingExp.map((c) => c.amount)))} por aprovar`} icon={<HiOutlineReceiptRefund />} tone="slate" />
      </KpiGrid>
      <div className="grid grid-cols-1 gap-4 lg:grid-cols-2">
        <BarChart title="Massa salarial líquida (6 meses)" data={payrollChart} format={(v) => fmtMoney(v)} />
        <BarChart title="Colaboradores por departamento" data={deptChart} />
      </div>
    </div>
  );
}
