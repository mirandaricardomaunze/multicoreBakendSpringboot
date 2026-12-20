/** Criar Documento Profissional — AiDocumentCreationView do desktop. */
import { HiOutlineDocumentText, HiOutlineBookmark } from 'react-icons/hi2';
import { useState } from 'react';
import { Button, Card, Input, Select, Textarea } from '@/components/ui';
import { useAction } from '@/hooks/api';
import { openBlob } from '@/api/http';
import { aiAssistantApi } from '@/api/modules/aiAssistant';
import type { AiAssistantResponse, AiProfessionalDocumentRequest } from '@/contracts/generated';
import { Feedback, type FeedbackMsg } from './Feedback';

export const DOCUMENT_TYPES = [
  { value: 'RELATORIO', label: 'Relatório' }, { value: 'MEMORANDO', label: 'Memorando' }, { value: 'PROPOSTA', label: 'Proposta' },
  { value: 'CARTA', label: 'Carta' }, { value: 'ACTA', label: 'Acta' }, { value: 'PLANO_ACCAO', label: 'Plano de Acção' },
];

export interface DocumentDraft { type: string; title: string; instructions: string }

export function buildRequest(d: DocumentDraft, analysis: AiAssistantResponse | null): AiProfessionalDocumentRequest | null {
  const title = d.title.trim(), instructions = d.instructions.trim();
  if (!title || instructions.length < 5) return null;
  return { documentType: d.type, title, instructions, analysis };
}

export function DocumentCreationView({ draft, setDraft, analysis }: {
  draft: DocumentDraft; setDraft: (d: DocumentDraft) => void; analysis: AiAssistantResponse | null;
}) {
  const [feedback, setFeedback] = useState<FeedbackMsg | null>(null);
  const [pdfBusy, setPdfBusy] = useState(false);
  const save = useAction((r: AiProfessionalDocumentRequest) => aiAssistantApi.saveDocument(r), {
    silentError: true, invalidate: [['ai', 'documents']],
    onSuccess: (doc) => setFeedback({ tone: 'success', text: `Documento ${doc.documentNumber} guardado como rascunho.` }),
  });

  const request = () => {
    const r = buildRequest(draft, analysis);
    if (!r) setFeedback({ tone: 'warning', text: 'Indique o título e descreva o documento pretendido.' });
    return r;
  };
  const generate = async () => {
    const r = request();
    if (!r) return;
    setPdfBusy(true);
    try { await openBlob(aiAssistantApi.renderDocument(r)); setFeedback(null); }
    catch (e) { setFeedback({ tone: 'error', text: `Não foi possível gerar o documento: ${(e as Error).message}` }); }
    finally { setPdfBusy(false); }
  };
  const doSave = () => {
    const r = request();
    if (r) save.mutate(r, { onError: (e) => setFeedback({ tone: 'error', text: `Não foi possível guardar o documento: ${e.message}` }) });
  };

  return (
    <Card title="Elaboração de Documento Institucional"
      actions={<>
        <span className="text-xs text-muted">Documentos fiscais e transaccionais continuam a exigir confirmação no módulo responsável.</span>
        <Button size="sm" variant="outline" icon={<HiOutlineBookmark />} loading={save.isPending} onClick={doSave}>Guardar no Histórico</Button>
        <Button size="sm" variant="success" icon={<HiOutlineDocumentText />} loading={pdfBusy} onClick={generate}>Gerar Documento</Button>
      </>}>
      <div className="space-y-3">
        <div className="flex flex-col gap-3 md:flex-row">
          <Select value={draft.type} onChange={(e) => setDraft({ ...draft, type: e.target.value })} options={DOCUMENT_TYPES} containerClassName="md:w-56" className="md:w-56" />
          <Input placeholder="Título do documento (ex.: Relatório Mensal de Operações)" value={draft.title} onChange={(e) => setDraft({ ...draft, title: e.target.value })} containerClassName="flex-1" />
        </div>
        <Textarea rows={8} value={draft.instructions} onChange={(e) => setDraft({ ...draft, instructions: e.target.value })} />
        {analysis && <p className="text-xs text-muted">A última análise da consulta será anexada como contexto do documento.</p>}
        <Feedback msg={feedback} />
      </div>
    </Card>
  );
}
