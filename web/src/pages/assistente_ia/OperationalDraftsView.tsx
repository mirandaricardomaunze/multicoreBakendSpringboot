/** Rascunho Operacional Controlado — AiOperationalDraftsView do desktop. */
import { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { HiOutlineArrowTopRightOnSquare, HiOutlineSparkles } from 'react-icons/hi2';
import { Button, Card, Textarea } from '@/components/ui';
import { useAction } from '@/hooks/api';
import { aiAssistantApi } from '@/api/modules/aiAssistant';
import type { AiOperationalDraftResponse } from '@/contracts/generated';
import { Feedback, type FeedbackMsg } from './Feedback';

export function OperationalDraftsView() {
  const navigate = useNavigate();
  const [request, setRequest] = useState('Ex.: Criar cotação; cliente: ABC; produto: Serviço mensal; quantidade: 1');
  const [draft, setDraft] = useState<AiOperationalDraftResponse | null>(null);
  const [feedback, setFeedback] = useState<FeedbackMsg | null>(null);

  const prepare = useAction((r: string) => aiAssistantApi.prepareOperationalDraft(r), {
    silentError: true,
    onSuccess: (d) => { setDraft(d); setFeedback({ tone: 'info', text: `Rascunho preparado para revisão no módulo ${d.targetModule}.` }); },
  });
  const submit = () => {
    const r = request.trim();
    if (r.length < 8) return setFeedback({ tone: 'warning', text: 'Descreva o rascunho e os dados conhecidos.' });
    setFeedback(null);
    prepare.mutate(r, { onError: (e) => setFeedback({ tone: 'error', text: `Não foi possível preparar o rascunho: ${e.message}` }) });
  };

  const explicit = draft?.explicitFields ?? [];
  const missing = draft?.missingFields ?? [];

  return (
    <div className="space-y-4">
      <Card title="Instrução em Linguagem Natural" actions={<span className="text-xs text-muted">Extrai apenas dados explícitos; não grava, não emite e não inventa registos.</span>}>
        <div className="flex flex-col gap-3 md:flex-row">
          <Textarea value={request} onChange={(e) => setRequest(e.target.value)} rows={2} containerClassName="flex-1" />
          <Button size="lg" icon={<HiOutlineSparkles />} loading={prepare.isPending} onClick={submit}>Preparar Rascunho</Button>
        </div>
      </Card>
      <Card title="Rascunho Controlado para Revisão"
        actions={<>
          <span className="text-xs text-amber-600">A revisão final e confirmação ocorrem obrigatoriamente no módulo de destino.</span>
          <Button size="sm" variant="outline" icon={<HiOutlineArrowTopRightOnSquare />} disabled={!draft?.targetModule}
            onClick={() => draft?.targetModule && navigate(`/${draft.targetModule}`)}>Abrir no Módulo</Button>
        </>}>
        {draft ? (
          <div className="space-y-3 whitespace-pre-wrap text-sm">
            <p>{draft.summary}</p>
            <p>{explicit.length ? `Campos explícitos: ${explicit.join('; ')}` : 'Nenhum campo estruturado reconhecido.'}</p>
            <p>{missing.length ? `Dados em falta: ${missing.join(', ')}` : 'Dados mínimos reconhecidos para revisão.'}</p>
            {draft.warning && <p className="text-amber-700 dark:text-amber-300">{draft.warning}</p>}
          </div>
        ) : <p className="text-sm text-muted">Os detalhes e campos identificados no rascunho serão apresentados aqui após a preparação.</p>}
        <div className="mt-3"><Feedback msg={feedback} /></div>
      </Card>
    </div>
  );
}
