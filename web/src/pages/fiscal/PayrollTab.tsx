/** IRPS & INSS Salarial — FiscalPayrollTab do desktop. */
import { useState } from 'react';
import { HiArrowPath, HiOutlinePrinter } from 'react-icons/hi2';
import { Badge, Button, Card, DataTable, ErrorState, type Column } from '@/components/ui';
import { openBlob } from '@/api/http';
import { useAction, useApi } from '@/hooks/api';
import { fiscalApi } from '@/api/modules/fiscal';
import type { PayrollFiscalLineDTO } from '@/contracts/generated';
import { fmtMoney } from '@/lib/format';
import { PeriodPicker, useCompanyId } from './shared';

export function PayrollTab() {
  const now = new Date();
  const companyId = useCompanyId();
  const [p, setP] = useState({ year: now.getFullYear(), month: now.getMonth() + 1 });
  const q = useApi(['fiscal', 'payroll', p.year, p.month], () => fiscalApi.fiscalSummary(p.year, p.month));
  const print = useAction(() => openBlob(fiscalApi.renderPayrollFiscalMap(companyId!, p.year, p.month)));
  const money = (k: keyof PayrollFiscalLineDTO) => (l: PayrollFiscalLineDTO) => fmtMoney(l[k] as number | null | undefined);
  const columns: Column<PayrollFiscalLineDTO>[] = [
    { key: 'employeeNumber', header: 'Nº' },
    { key: 'employeeName', header: 'Colaborador' },
    { key: 'taxId', header: 'NUIT' },
    { key: 'inssNumber', header: 'Nº INSS' },
    { key: 'grossPay', header: 'Bruto', align: 'right', render: money('grossPay') },
    { key: 'taxableIncome', header: 'Tributável', align: 'right', render: money('taxableIncome') },
    { key: 'irps', header: 'IRPS', align: 'right', render: money('irps') },
    { key: 'employeeInss', header: 'INSS Trab.', align: 'right', render: money('employeeInss') },
    { key: 'employerInss', header: 'INSS Patronal', align: 'right', render: money('employerInss') },
  ];
  return (
    <>
      <Card className="mb-4" bodyClassName="flex flex-wrap items-end gap-3">
        <PeriodPicker year={p.year} month={p.month} onChange={(year, month) => setP({ year, month })} />
        <Button variant="outline" icon={<HiArrowPath />} onClick={() => q.refetch()}>Actualizar Mapa</Button>
        <Button variant="outline" icon={<HiOutlinePrinter />} loading={print.isPending} disabled={!companyId} onClick={() => print.mutate()}>Imprimir Mapa Fiscal</Button>
        <div className="ml-auto flex gap-2">
          <Badge tone="blue">IRPS: {fmtMoney(q.data?.irpsWithheld ?? 0)}</Badge>
          <Badge tone="amber">INSS total: {fmtMoney(q.data?.totalInss ?? 0)}</Badge>
        </div>
      </Card>
      {q.error ? <ErrorState error={q.error} onRetry={() => q.refetch()} />
        : <DataTable columns={columns} rows={q.data?.lines} loading={q.isLoading} rowKey={(l, i) => `${l.employeeNumber}-${i}`} />}
    </>
  );
}
