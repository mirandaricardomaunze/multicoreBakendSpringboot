/** Assistente de Gestão & Inteligência — AiManagementAssistantPanel do desktop. */
import { useState } from 'react';
import { HiOutlineArchiveBox, HiOutlineCpuChip, HiOutlineDocumentText, HiOutlineSparkles, HiOutlineLightBulb } from 'react-icons/hi2';
import { PageHeader, Tabs, useTab } from '@/components/ui';
import type { AiAssistantResponse } from '@/contracts/generated';
import { AnalysisView } from './AnalysisView';
import { OperationalDraftsView } from './OperationalDraftsView';
import { buildRequest, DocumentCreationView, type DocumentDraft } from './DocumentCreationView';
import { DocumentHistoryView } from './DocumentHistoryView';

export default function AssistenteIaPage() {
  const [tab, setTab] = useTab('analysis');
  const [response, setResponse] = useState<AiAssistantResponse | null>(null);
  const [draft, setDraft] = useState<DocumentDraft>({
    type: 'RELATORIO', title: '', instructions: 'Descreva o objectivo, destinatário e os pontos que devem constar no documento.',
  });

  return (
    <>
      <PageHeader title="Assistente de Gestão & Inteligência" icon={<HiOutlineCpuChip />}
        subtitle="Análise executiva, rascunhos operacionais e elaboração de documentos institucionais" />
      <Tabs active={tab} onChange={setTab} tabs={[
        { id: 'analysis', label: 'Consulta & Análise', icon: <HiOutlineLightBulb /> },
        { id: 'drafts', label: 'Rascunho Operacional Controlado', icon: <HiOutlineSparkles /> },
        { id: 'document', label: 'Criar Documento Profissional', icon: <HiOutlineDocumentText /> },
        { id: 'history', label: 'Arquivo & Versões', icon: <HiOutlineArchiveBox /> },
      ]} />
      {tab === 'analysis' && <AnalysisView response={response} onResponse={setResponse} />}
      {tab === 'drafts' && <OperationalDraftsView />}
      {tab === 'document' && <DocumentCreationView draft={draft} setDraft={setDraft} analysis={response} />}
      {tab === 'history' && <DocumentHistoryView buildCurrentRequest={() => buildRequest(draft, response)} />}
    </>
  );
}
