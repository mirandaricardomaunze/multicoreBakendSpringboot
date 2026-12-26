/** Apuramento IVA — FiscalIvaTab do desktop (KPIs, vendas/compras, declaração PDF, exportação e validação SAF-T). */
import { useState } from 'react';
import {
  HiArrowPath, HiOutlineArrowDown, HiOutlineArrowUp, HiOutlineCheckCircle, HiOutlineClock, HiOutlineDocumentArrowDown,
  HiOutlinePrinter, HiOutlineScale,
} from 'react-icons/hi2';
import toast from 'react-hot-toast';
import { Button, Card, DataTable, ErrorState, Input, KpiCard, KpiGrid, Modal, type Column } from '@/components/ui';
import { openBlob } from '@/api/http';
import { useAction, useApi } from '@/hooks/api';
import { fiscalApi } from '@/api/modules/fiscal';
import type { IvaLineDTO, SaftValidationResult } from '@/contracts/generated';
import { fmtMoney } from '@/lib/format';
import { PeriodPicker, lastDay, pad2, parseNumber, useCompanyId } from './shared';

export interface IvaPeriod { year: number; month: number; previousCredit: number }

export function useIvaDeclaration(p: IvaPeriod) {
  const companyId = useCompanyId();
  return useAction(() => openBlob(fiscalApi.renderIvaDeclaration(companyId!, p.year, p.month, p.previousCredit)));
}

const lineCols = (partner: string): Column<IvaLineDTO>[] => [
  { key: 'documentNumber', header: 'Documento' },
  { key: 'partner', header: partner },
  { key: 'base', header: 'Base', align: 'right', render: (l) => fmtMoney(l.base) },
  { key: 'tax', header: 'IVA', align: 'right', render: (l) => fmtMoney(l.tax) },
  { key: 'total', header: 'Total', align: 'right', render: (l) => fmtMoney(l.total) },
];

export function IvaTab({ period, onPeriod }: { period: IvaPeriod; onPeriod: (p: IvaPeriod) => void }) {
  const companyId = useCompanyId();
  const [creditText, setCreditText] = useState(period.previousCredit ? String(period.previousCredit) : '');
  const [validation, setValidation] = useState<SaftValidationResult | null>(null);
  const { year, month, previousCredit } = period;
  const q = useApi(['fiscal', 'iva', year, month, previousCredit], () => fiscalApi.ivaSummary(companyId!, year, month, previousCredit), { enabled: companyId != null });
  const print = useIvaDeclaration(period);
  const from = `${year}-${pad2(month)}-01`;
  const to = `${year}-${pad2(month)}-${pad2(lastDay(year, month))}`;

  const exportSaft = useAction(async () => {
    const exp = await fiscalApi.exportSaft(companyId!, from, to);
    const blob = new Blob([exp?.xml ?? ''], { type: 'application/xml' });
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url; a.download = `saft_vendas_${year}-${pad2(month)}.xml`;
    document.body.appendChild(a); a.click(); a.remove();
    setTimeout(() => URL.revokeObjectURL(url), 10_000);
    return exp;
  }, { success: (e) => `Exportação SAF-T gravada (${e?.numberOfInvoices ?? 0} faturas, ${e?.numberOfCreditNotes ?? 0} notas de crédito, `
    + `${e?.numberOfDebitNotes ?? 0} notas de débito, ${e?.numberOfReceipts ?? 0} recibos), venda líquida ${fmtMoney(e?.totalGross)}.` });

  const validate = useAction(() => fiscalApi.validateSaft(companyId!, from, to), {
    onSuccess: (r) => {
      if (!r.xsdConfigured) toast(r.message ?? 'Esquema XSD não configurado.');
      else if (r.valid) toast.success(`SAF-T de ${month}/${year} validado face ao esquema XSD.`);
      else setValidation(r);
    },
  });

  const applyCredit = () => {
    const v = parseNumber(creditText);
    onPeriod({ ...period, previousCredit: v != null && v > 0 ? v : 0 });
  };

  const s = q.data;
  const payable = s?.fiscalStatus === 'A_PAGAR';

  return (
    <>
      <Card className="mb-4" bodyClassName="flex flex-wrap items-end gap-3">
        <PeriodPicker year={year} month={month} onChange={(y, m) => onPeriod({ ...period, year: y, month: m })} />
        <Input label="Crédito Anterior (MT)" inputMode="decimal" value={creditText} onChange={(e) => setCreditText(e.target.value)}
          onBlur={applyCredit} onKeyDown={(e) => e.key === 'Enter' && applyCredit()} containerClassName="w-40" placeholder="0,00" />
        <Button variant="outline" icon={<HiArrowPath />} onClick={() => { applyCredit(); q.refetch(); }}>Recalcular</Button>
        <div className="ml-auto flex flex-wrap gap-2">
          <Button variant="outline" icon={<HiOutlinePrinter />} loading={print.isPending} onClick={() => print.mutate()}>Imprimir Declaração IVA</Button>
          <Button variant="outline" icon={<HiOutlineDocumentArrowDown />} loading={exportSaft.isPending} onClick={() => exportSaft.mutate()}>Exportar SAF-T (Vendas)</Button>
          <Button variant="outline" icon={<HiOutlineCheckCircle />} loading={validate.isPending} onClick={() => validate.mutate()}>Validar SAF-T</Button>
        </div>
      </Card>
      {q.error ? <ErrorState error={q.error} onRetry={() => q.refetch()} /> : (
        <>
          <KpiGrid>
            <KpiCard label="IVA Liquidado (Vendas)" value={fmtMoney(s?.outputTax ?? 0)} hint={`Base: ${fmtMoney(s?.salesBase ?? 0)}`} icon={<HiOutlineArrowUp />} tone="blue" />
            <KpiCard label="IVA Deduzido (Compras)" value={fmtMoney(s?.inputTax ?? 0)} hint={`Base: ${fmtMoney(s?.purchasesBase ?? 0)}`} icon={<HiOutlineArrowDown />} tone="slate" />
            <KpiCard label="Crédito Anterior" value={fmtMoney(s?.previousCredit ?? 0)} hint="Reporte anterior" icon={<HiOutlineClock />} tone="blue" />
            <KpiCard label="Saldo Fiscal Líquido" value={s ? fmtMoney(payable ? s.payableAmount : s.creditToCarry) : '—'}
              hint={!s ? 'A calcular…' : payable ? 'A entregar ao Estado' : 'Crédito a reportar'} icon={<HiOutlineScale />} tone={payable ? 'amber' : 'green'} />
          </KpiGrid>
          <div className="grid gap-4 xl:grid-cols-2">
            <div>
              <h3 className="mb-2 text-sm font-semibold">Vendas do Período</h3>
              <DataTable columns={lineCols('Cliente')} rows={s?.sales} loading={q.isLoading} rowKey={(l, i) => `${l.documentNumber}-${i}`} />
            </div>
            <div>
              <h3 className="mb-2 text-sm font-semibold">Compras do Período</h3>
              <DataTable columns={lineCols('Fornecedor')} rows={s?.purchases} loading={q.isLoading} rowKey={(l, i) => `${l.documentNumber}-${i}`} />
            </div>
          </div>
        </>
      )}
      <Modal open={!!validation} onClose={() => setValidation(null)} title="Validação SAF-T — Inconsistências" size="lg"
        footer={<Button onClick={() => setValidation(null)}>Fechar</Button>}>
        <p className="mb-2 text-sm">{validation?.message}</p>
        <ul className="max-h-[50vh] list-disc space-y-1 overflow-y-auto pl-5 font-mono text-xs">
          {(validation?.errors ?? []).map((e, i) => <li key={i}>{e}</li>)}
        </ul>
      </Modal>
    </>
  );
}
