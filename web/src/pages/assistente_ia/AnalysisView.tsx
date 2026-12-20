/** Consulta & Análise — AiAnalysisView do desktop. */
import { useState } from 'react';
import { HiOutlineDocumentText, HiOutlineLightBulb, HiOutlineArrowDownTray } from 'react-icons/hi2';
import { Button, Card, DataTable, Tabs, Textarea, type Column } from '@/components/ui';
import { useAction } from '@/hooks/api';
import { downloadBlob, openBlob } from '@/api/http';
import { aiAssistantApi } from '@/api/modules/aiAssistant';
import type { AiAssistantResponse, AiEvidenceDTO } from '@/contracts/generated';
import { fmtNumber } from '@/lib/format';
import { Feedback, type FeedbackMsg } from './Feedback';

const CHIPS: Array<[string, string]> = [
  ['Vendas 30 Dias', 'Como estão as vendas nos últimos 30 dias?'],
  ['Stock Crítico', 'Quais artigos estão esgotados ou com stock crítico?'],
  ['Contas a Receber', 'Quais clientes têm faturas vencidas e saldos pendentes?'],
  ['Desempenho Geral', 'Qual é o resumo executivo das operações da empresa?'],
];

export function AnalysisView({ response, onResponse }: { response: AiAssistantResponse | null; onResponse: (r: AiAssistantResponse) => void }) {
  const [question, setQuestion] = useState('Como estão as vendas nos últimos 30 dias?');
  const [tab, setTab] = useState('answer');
  const [feedback, setFeedback] = useState<FeedbackMsg | null>(null);
  const [reportBusy, setReportBusy] = useState(false);

  const ask = useAction((q: string) => aiAssistantApi.ask(q), {
    silentError: true,
    onSuccess: (r) => {
      onResponse(r);
      setFeedback({ tone: 'info', text: r.externalModelUsed ? 'Análise gerada pelo modelo configurado.' : 'Análise local segura; modelo externo indisponível ou não configurado.' });
    },
  });
  const submit = () => {
    const q = question.trim();
    if (q.length < 3) return setFeedback({ tone: 'warning', text: 'Escreva uma pergunta com pelo menos três caracteres.' });
    setFeedback(null);
    ask.mutate(q, { onError: (e) => setFeedback({ tone: 'error', text: `Não foi possível consultar o assistente: ${e.message}` }) });
  };
  const report = async () => {
    if (!response) return;
    setReportBusy(true);
    try { await openBlob(aiAssistantApi.renderReport(response)); }
    catch (e) { setFeedback({ tone: 'error', text: `Não foi possível gerar o relatório: ${(e as Error).message}` }); }
    finally { setReportBusy(false); }
  };

  const evidence = response?.evidence ?? [];
  const exportCsv = () => {
    const esc = (v: unknown) => `"${String(v ?? '').replace(/"/g, '""')}"`;
    const csv = ['Indicador;Valor;Período', ...evidence.map((e) => [e.label, e.value, e.period].map(esc).join(';'))].join('\n');
    void downloadBlob(Promise.resolve(new Blob([`﻿${csv}`], { type: 'text/csv;charset=utf-8' })), 'evidencias-analise-ia.csv');
  };
  const columns: Column<AiEvidenceDTO>[] = [
    { key: 'label', header: 'Indicador' },
    { key: 'value', header: 'Valor', align: 'right', render: (e) => fmtNumber(e.value) },
    { key: 'period', header: 'Período' },
  ];

  return (
    <div className="space-y-4">
      <Card title="Pergunta" actions={<span className="text-xs text-amber-600">A IA apenas recomenda; confirme sempre os valores nos módulos operacionais.</span>}>
        <div className="flex flex-col gap-3 md:flex-row">
          <Textarea value={question} onChange={(e) => setQuestion(e.target.value)} rows={2} containerClassName="flex-1"
            onKeyDown={(e) => { if (e.key === 'Enter' && (e.ctrlKey || e.metaKey)) submit(); }} />
          <Button variant="success" size="lg" icon={<HiOutlineLightBulb />} loading={ask.isPending} onClick={submit}>Analisar</Button>
        </div>
        <div className="mt-3 flex flex-wrap items-center gap-2">
          <span className="text-xs text-muted">Sugestões:</span>
          {CHIPS.map(([label, q]) => <Button key={label} size="xs" variant="outline" onClick={() => setQuestion(q)}>{label}</Button>)}
        </div>
      </Card>
      <Tabs active={tab} onChange={setTab} tabs={[
        { id: 'answer', label: 'Análise Executiva' },
        { id: 'evidence', label: evidence.length ? `Evidências & Indicadores (${evidence.length})` : 'Evidências & Indicadores' },
      ]} />
      {tab === 'answer' ? (
        <Card title="Análise Executiva" actions={<Button size="sm" variant="outline" icon={<HiOutlineDocumentText />} disabled={!response} loading={reportBusy} onClick={report}>Gerar Relatório PDF</Button>}>
          <Feedback msg={feedback} />
          <p className="min-h-[120px] whitespace-pre-wrap text-sm">{response?.answer ?? ''}</p>
          {response?.notice && <p className="mt-3 text-xs text-muted">{response.notice}</p>}
        </Card>
      ) : (
        <Card title="Evidências da Análise" bodyClassName="p-0"
          actions={<>
            <span className="text-xs text-muted">Indicadores e dados contabilísticos/operacionais que sustentam a análise.</span>
            <Button size="sm" variant="outline" icon={<HiOutlineArrowDownTray />} disabled={!evidence.length} onClick={exportCsv}>Exportar</Button>
          </>}>
          <DataTable columns={columns} rows={evidence} rowKey={(e, i) => `${e.metric}-${i}`} search={false}
            empty={<div className="py-10 text-center text-sm text-muted">Sem evidências. Submeta uma pergunta para ver os indicadores calculados.</div>} />
        </Card>
      )}
    </div>
  );
}
