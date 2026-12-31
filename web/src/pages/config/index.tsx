/** /config — ConfigPanel do desktop (todos os separadores portáveis para a web). */
import { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import {
  HiOutlineArrowsRightLeft, HiOutlineChatBubbleLeftRight, HiOutlineCircleStack, HiOutlineClipboardDocumentList, HiOutlineDocumentText,
  HiOutlineHeart, HiOutlineIdentification, HiOutlineArrowUpTray, HiOutlinePuzzlePiece, HiOutlineShieldCheck, HiOutlineTableCells,
  HiOutlineWrenchScrewdriver, HiOutlineScale,
} from 'react-icons/hi2';
import { Button, Card, PageHeader, Tabs, useTab } from '@/components/ui';
import { useSession } from '@/auth/session';
import { AuditLogTab } from './AuditLogTab';
import { BackupsTab } from './BackupsTab';
import { AccessTab } from './AccessTab';
import { DocumentsTab } from './DocumentsTab';
import { SupportTab } from './SupportTab';
import { SubscriptionTab } from './SubscriptionTab';
import { ActivityTab } from './ActivityTab';
import { DataImportTab } from './DataImportTab';
import { IntegrationsTab } from './IntegrationsTab';
import { LicenseTab } from './LicenseTab';
import { useIsAdmin, useIsManager } from '@/hooks/useAccess';
import { ApprovalLimitsTab } from './ApprovalLimitsTab';
import { SystemMonitoringDialog } from '@/components/domain/SystemMonitoringDialog';

export default function ConfigPage() {
  const superAdmin = useSession((s) => s.superAdmin);
  const admin = useIsAdmin(); // a gestão de utilizadores é só de administradores (AppUserService.requireAdmin)
  const manager = useIsManager();
  const [tab, setTab] = useTab('auditoria');
  const [monitoring, setMonitoring] = useState(false);
  const tabs = [
    { id: 'auditoria', label: 'Log de Auditoria Geral', icon: <HiOutlineClipboardDocumentList /> },
    ...(superAdmin ? [{ id: 'backups', label: 'Cópias de Segurança e Integridade', icon: <HiOutlineCircleStack /> }] : []),
    ...(admin ? [{ id: 'utilizadores', label: 'Utilizadores & Permissões', icon: <HiOutlineShieldCheck /> }] : []),
    ...(manager ? [{ id: 'aprovacoes', label: 'Limites de Aprovação', icon: <HiOutlineScale /> }] : []),
    { id: 'documentos', label: 'Colunas dos Documentos', icon: <HiOutlineTableCells /> },
    { id: 'suporte', label: 'Suporte à Plataforma', icon: <HiOutlineChatBubbleLeftRight /> },
    { id: 'assinatura', label: 'A Minha Assinatura', icon: <HiOutlineIdentification /> },
    { id: 'actividade', label: 'Perfil de Actividade', icon: <HiOutlineWrenchScrewdriver /> },
    { id: 'importar', label: 'Importar dados', icon: <HiOutlineArrowUpTray /> },
    { id: 'financas', label: 'Câmbios e Centros de Custo', icon: <HiOutlineArrowsRightLeft /> },
    { id: 'integracoes', label: 'Integrações', icon: <HiOutlinePuzzlePiece /> },
    { id: 'licenca', label: 'Contrato de Licença', icon: <HiOutlineDocumentText /> },
  ];
  const current = tabs.some((t) => t.id === tab) ? tab : 'auditoria';
  return (
    <div>
      <PageHeader title="Configurações" subtitle="Auditoria, utilizadores, documentos, assinatura, integrações e sistema"
        actions={<Button variant="outline" icon={<HiOutlineHeart />} onClick={() => setMonitoring(true)}>Diagnóstico e Saúde</Button>} />
      <Tabs tabs={tabs} active={current} onChange={setTab} />
      {current === 'auditoria' && <AuditLogTab />}
      {current === 'backups' && superAdmin && <BackupsTab />}
      {current === 'utilizadores' && admin && <AccessTab />}
      {current === 'aprovacoes' && manager && <ApprovalLimitsTab />}
      {current === 'documentos' && <DocumentsTab />}
      {current === 'suporte' && <SupportTab />}
      {current === 'assinatura' && <SubscriptionTab />}
      {current === 'actividade' && <ActivityTab />}
      {current === 'importar' && <DataImportTab />}
      {current === 'financas' && <FinanceLinks />}
      {current === 'integracoes' && <IntegrationsTab />}
      {current === 'licenca' && <LicenseTab />}
      <SystemMonitoringDialog open={monitoring} onClose={() => setMonitoring(false)} />
    </div>
  );
}

/** Câmbios e centros de custo vivem nos módulos Finanças e Contabilidade da web. */
function FinanceLinks() {
  const navigate = useNavigate();
  return (
    <div className="grid gap-4 md:grid-cols-2">
      <Card title="Câmbios e Moeda Base">
        <p className="mb-3 text-sm text-muted">As taxas de câmbio e a moeda base são geridas no módulo Financeiro.</p>
        <Button icon={<HiOutlineArrowsRightLeft />} onClick={() => navigate('/financeiro?tab=cambios')}>Abrir Câmbios</Button>
      </Card>
      <Card title="Centros de Custo">
        <p className="mb-3 text-sm text-muted">Os centros de custo são geridos no módulo de Contabilidade.</p>
        <Button icon={<HiOutlineScale />} onClick={() => navigate('/contabilidade?tab=centros')}>Abrir Centros de Custo</Button>
      </Card>
    </div>
  );
}
