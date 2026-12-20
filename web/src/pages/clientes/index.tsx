/**
 * Clientes — equivalente web do ClientesPanel do desktop:
 * Directório de Clientes · Risco de Crédito & Cobrança (Antiguidade) · Conta Corrente & Reconciliação,
 * mais o Radar Inteligente de Cobranças (CollectionRadarDialog).
 */
import { useState } from 'react';
import { HiOutlineIdentification, HiOutlineSignal, HiOutlineBookOpen, HiOutlineBanknotes, HiOutlineDocumentText } from 'react-icons/hi2';
import { Button, PageHeader, Tabs, useTab } from '@/components/ui';
import { useIsManager } from '@/hooks/useAccess';
import { ClientDirectory } from './ClientDirectory';
import { CreditRiskTab } from './CreditRiskTab';
import { CustomerStatementTab } from './CustomerStatementTab';
import { CollectionRadarModal } from './CollectionRadarModal';

export default function ClientesPage() {
  const [tab, setTab] = useTab('directorio');
  const [statementClient, setStatementClient] = useState<number | null>(null);
  const [radar, setRadar] = useState(false);
  // Credit risk and statements are management areas (ApiRolePolicy): a seller only gets the directory.
  const manager = useIsManager();

  return (
    <>
      <PageHeader title="Clientes" subtitle="Directório, risco de crédito e conta corrente" icon={<HiOutlineIdentification />}
        actions={<Button variant="outline" icon={<HiOutlineSignal />} onClick={() => setRadar(true)}>Radar de Cobranças</Button>} />
      <Tabs active={tab} onChange={setTab} tabs={[
        { id: 'directorio', label: 'Directório de Clientes', icon: <HiOutlineBookOpen /> },
        ...(manager ? [
          { id: 'risco', label: 'Risco de Crédito & Cobrança (Antiguidade)', icon: <HiOutlineBanknotes /> },
          { id: 'conta', label: 'Conta Corrente & Reconciliação', icon: <HiOutlineDocumentText /> },
        ] : []),
      ]} />
      {tab === 'directorio' && <ClientDirectory onOpenStatement={manager ? (id) => { setStatementClient(id); setTab('conta'); } : undefined} />}
      {tab === 'risco' && manager && <CreditRiskTab />}
      {tab === 'conta' && manager && <CustomerStatementTab clientId={statementClient} onClientChange={setStatementClient} />}
      <CollectionRadarModal open={radar} onClose={() => setRadar(false)} />
    </>
  );
}
