/** Consola da Plataforma (superadmin) — PlataformaPanel do desktop. */
import { useState } from 'react';
import {
  HiOutlineBuildingOffice2, HiOutlineCodeBracket, HiOutlineCurrencyDollar, HiOutlineHeart, HiOutlineLifebuoy, HiOutlineServerStack, HiOutlineUsers,
} from 'react-icons/hi2';
import { Button, Card, EmptyState, PageHeader, Tabs, useTab } from '@/components/ui';
import { useSession } from '@/auth/session';
import { CompaniesTab } from './CompaniesTab';
import { SubscriptionsTab } from './SubscriptionsTab';
import { UsersTab } from './UsersTab';
import { SupportTicketsTab } from './SupportTicketsTab';
import { ClientVersionsTab } from './ClientVersionsTab';
import { SystemMonitoringDialog } from '@/components/domain/SystemMonitoringDialog';

export default function PlataformaPage() {
  const superAdmin = useSession((s) => s.superAdmin);
  const [tab, setTab] = useTab('companies');
  const [monitoring, setMonitoring] = useState(false);

  if (!superAdmin) {
    return <EmptyState title="Acesso reservado" description="A consola da Plataforma está disponível apenas para o super-administrador." />;
  }

  return (
    <>
      <PageHeader title="Plataforma" subtitle="Consola do super-administrador: empresas, assinaturas, utilizadores e assistência" icon={<HiOutlineServerStack />} />
      <Tabs active={tab} onChange={setTab} tabs={[
        { id: 'companies', label: 'Empresas', icon: <HiOutlineBuildingOffice2 /> },
        { id: 'subscriptions', label: 'Assinaturas & Pagamentos', icon: <HiOutlineCurrencyDollar /> },
        { id: 'users', label: 'Utilizadores', icon: <HiOutlineUsers /> },
        { id: 'support', label: 'Assistência', icon: <HiOutlineLifebuoy /> },
        { id: 'versions', label: 'Versões dos Clientes', icon: <HiOutlineCodeBracket /> },
        { id: 'health', label: 'Saúde & Diagnóstico', icon: <HiOutlineHeart /> },
      ]} />
      {tab === 'companies' && <CompaniesTab />}
      {tab === 'subscriptions' && <SubscriptionsTab />}
      {tab === 'users' && <UsersTab />}
      {tab === 'support' && <SupportTicketsTab />}
      {tab === 'versions' && <ClientVersionsTab />}
      {tab === 'health' && (
        <Card>
          <div className="flex flex-col items-center gap-3 py-10 text-center">
            <HiOutlineHeart className="h-12 w-12 text-cyan-500" />
            <h3 className="text-lg font-semibold">Consola de Observabilidade & Diagnóstico</h3>
            <p className="max-w-lg text-sm text-muted">Monitore em tempo real a integridade da persistência, pool HikariCP, memória JVM, espaço em disco e subsistemas de faturação e auditoria.</p>
            <Button variant="success" onClick={() => setMonitoring(true)}>Abrir Diagnóstico do Sistema</Button>
          </div>
        </Card>
      )}
      <SystemMonitoringDialog open={monitoring} onClose={() => setMonitoring(false)} />
    </>
  );
}
