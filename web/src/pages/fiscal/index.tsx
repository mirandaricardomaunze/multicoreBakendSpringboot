/**
 * Área Fiscal — FiscalPanel do desktop.
 * Separadores: Apuramento IVA, Taxas Fiscais, Retenções na Fonte, IRPS & INSS Salarial e Declarações.
 */
import { useState } from 'react';
import { HiOutlineDocumentText, HiOutlineReceiptPercent, HiOutlineScale, HiOutlineUserGroup, HiOutlineBanknotes, HiOutlinePercentBadge } from 'react-icons/hi2';
import { Button, Card, PageHeader, Tabs, useTab } from '@/components/ui';
import { IvaTab, useIvaDeclaration, type IvaPeriod } from './IvaTab';
import { TaxRatesTab } from './TaxRatesTab';
import { WithholdingsTab } from './WithholdingsTab';
import { PayrollTab } from './PayrollTab';
import { MONTHS } from './shared';

export default function FiscalPage() {
  const [tab, setTab] = useTab('iva');
  const now = new Date();
  const [period, setPeriod] = useState<IvaPeriod>({ year: now.getFullYear(), month: now.getMonth() + 1, previousCredit: 0 });
  return (
    <>
      <PageHeader title="Área Fiscal" subtitle="IVA, taxas, retenções na fonte, IRPS/INSS e declarações à Autoridade Tributária" icon={<HiOutlineReceiptPercent />} />
      <Tabs active={tab} onChange={setTab} tabs={[
        { id: 'iva', label: 'Apuramento IVA', icon: <HiOutlinePercentBadge /> },
        { id: 'taxas', label: 'Taxas Fiscais', icon: <HiOutlineScale /> },
        { id: 'retencoes', label: 'Retenções na Fonte', icon: <HiOutlineBanknotes /> },
        { id: 'salarial', label: 'IRPS & INSS Salarial', icon: <HiOutlineUserGroup /> },
        { id: 'declaracoes', label: 'Declarações', icon: <HiOutlineDocumentText /> },
      ]} />
      {tab === 'iva' && <IvaTab period={period} onPeriod={setPeriod} />}
      {tab === 'taxas' && <TaxRatesTab />}
      {tab === 'retencoes' && <WithholdingsTab />}
      {tab === 'salarial' && <PayrollTab />}
      {tab === 'declaracoes' && <DeclarationsTab period={period} />}
    </>
  );
}

/** FiscalDeclarationsTab: imprime a declaração do período escolhido no separador IVA. */
function DeclarationsTab({ period }: { period: IvaPeriod }) {
  const print = useIvaDeclaration(period);
  return (
    <Card title="Documentos para a Autoridade Tributária">
      <p className="mb-4 text-sm text-muted">
        Estes documentos são exportados em PDF profissional, prontos para impressão e arquivo. Inclua todas as faturas aprovadas/pagas
        e compras não-canceladas do período seleccionado ({MONTHS[period.month - 1]} de {period.year}, definido no separador Apuramento IVA).
      </p>
      <Button variant="outline" size="lg" icon={<HiOutlineDocumentText />} loading={print.isPending} onClick={() => print.mutate()}>Declaração Mensal de IVA</Button>
    </Card>
  );
}
