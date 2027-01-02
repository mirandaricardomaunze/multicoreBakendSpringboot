/** Arquivo & Versões — AiDocumentHistoryView + AiDocumentComparisonDialog do desktop. */
import { useState } from 'react';
import {
  HiArrowPath, HiOutlineArchiveBox, HiOutlineCheck, HiOutlineDocumentDuplicate, HiOutlineDocumentText, HiOutlinePaperAirplane, HiOutlineViewColumns, HiOutlineXMark,
} from 'react-icons/hi2';
import { Button, DataTable, Input, Modal, ReasonDialog, StatusBadge, type Column, ActionMenu } from '@/components/ui';
import { useAction, useApi } from '@/hooks/api';
import { useSelfApproval } from '@/hooks/useAccess';
import { openBlob } from '@/api/http';
import { aiAssistantApi } from '@/api/modules/aiAssistant';
import type { AiDocumentVersionDTO, AiManagedDocumentDTO, AiProfessionalDocumentRequest } from '@/contracts/generated';
import { fmtDateTime } from '@/lib/format';
import { Feedback, type FeedbackMsg } from './Feedback';
import { DOCUMENT_TYPES } from './DocumentCreationView';
import { statusLabel } from '@/lib/labels';

export function DocumentHistoryView({ buildCurrentRequest }: { buildCurrentRequest: () => AiProfessionalDocumentRequest | null }) {
  const [search, setSearch] = useState('');
  const [query, setQuery] = useState('');
  const [selected, setSelected] = useState<AiManagedDocumentDTO | null>(null);
  const ownDocument = useSelfApproval()(selected?.authorUsername);
  const [feedback, setFeedback] = useState<FeedbackMsg | null>(null);
  const [rejecting, setRejecting] = useState(false);
  const [compare, setCompare] = useState<[AiDocumentVersionDTO, AiDocumentVersionDTO] | null>(null);
  const [busy, setBusy] = useState(false);
  const docs = useApi(['ai', 'documents', query], () => aiAssistantApi.searchDocuments(query));

  const refresh = () => (search.trim() === query ? docs.refetch() : setQuery(search.trim()));
  const act = useAction(({ id, fn }: { id: number; label: string; fn: (id: number) => Promise<AiManagedDocumentDTO> }) => fn(id), {
    silentError: true, invalidate: [['ai', 'documents']],
    onSuccess: (r) => { setFeedback({ tone: 'success', text: `Documento actualizado: ${statusLabel(r.status)}.` }); setSelected(null); },
  });
  const reject = useAction(({ id, reason }: { id: number; reason: string }) => aiAssistantApi.rejectDocument(id, reason), {
    success: 'Documento rejeitado.', invalidate: [['ai', 'documents']], onSuccess: () => { setRejecting(false); setSelected(null); },
  });

  const need = () => {
    if (!selected?.id) { setFeedback({ tone: 'warning', text: 'Seleccione um documento no histórico.' }); return null; }
    return selected;
  };
  const run = (label: string, fn: (id: number) => Promise<AiManagedDocumentDTO>) => {
    const d = need();
    if (d) act.mutate({ id: d.id!, label, fn }, { onError: (e) => setFeedback({ tone: 'error', text: `Não foi possível ${label} o documento: ${e.message}` }) });
  };
  const withBusy = async (f: () => Promise<void>, err: string) => {
    setBusy(true);
    try { await f(); } catch (e) { setFeedback({ tone: 'error', text: `${err}: ${(e as Error).message}` }); } finally { setBusy(false); }
  };
  const openPdf = () => { const d = need(); if (d) void withBusy(() => openBlob(aiAssistantApi.getDocumentPdf(d.id!, d.currentVersion)), 'Não foi possível abrir o PDF'); };
  const newVersion = () => {
    const d = need(); if (!d) return;
    const req = buildCurrentRequest();
    if (!req) { setFeedback({ tone: 'warning', text: 'Preencha o título e a descrição no separador «Criar Documento Profissional» para criar a nova versão.' }); return; }
    void withBusy(async () => {
      const r = await aiAssistantApi.createDocumentVersion(d.id!, req);
      setFeedback({ tone: 'success', text: `Nova versão ${r.currentVersion} guardada como rascunho.` });
      await docs.refetch();
    }, 'Não foi possível criar a nova versão');
  };
  const compareVersions = () => {
    const d = need(); if (!d) return;
    void withBusy(async () => {
      const v = await aiAssistantApi.documentVersions(d.id!);
      if (v.length < 2) { setFeedback({ tone: 'warning', text: 'O documento precisa de pelo menos duas versões para comparar.' }); return; }
      setCompare([v[0], v[1]]);
    }, 'Não foi possível comparar as versões');
  };

  const typeLabel = (t?: string | null) => DOCUMENT_TYPES.find((x) => x.value === t)?.label ?? t ?? '—';
  const columns: Column<AiManagedDocumentDTO>[] = [
    { key: 'documentNumber', header: 'Número' },
    { key: 'title', header: 'Título' },
    { key: 'documentType', header: 'Tipo', value: (d) => typeLabel(d.documentType) },
    { key: 'currentVersion', header: 'Versão', align: 'right' },
    { key: 'status', header: 'Estado', render: (d) => <StatusBadge status={d.status} /> },
    { key: 'authorUsername', header: 'Autor' },
    { key: 'createdAt', header: 'Criado em', render: (d) => fmtDateTime(d.createdAt) },
  ];

  return (
    <>
      <div className="mb-3 flex flex-wrap items-center gap-2">
        <Input placeholder="Número, título, tipo…" title="Pesquisar número, título, tipo ou estado" value={search} onChange={(e) => setSearch(e.target.value)}
          onKeyDown={(e) => e.key === 'Enter' && refresh()} containerClassName="w-full max-w-sm" />
        <Button size="sm" variant="outline" icon={<HiArrowPath />} onClick={refresh}>Actualizar</Button>
        <div className="ml-auto flex flex-wrap gap-1">
          <ActionMenu label="Acções">
            <Button size="sm" variant="outline" icon={<HiOutlinePaperAirplane />} onClick={() => run('submeter', aiAssistantApi.submitDocument)}>Submeter para revisão</Button>
            <Button size="sm" variant="success" icon={<HiOutlineCheck />} disabledReason={ownDocument} onClick={() => run('aprovar', aiAssistantApi.approveDocument)}>Aprovar</Button>
            <Button size="sm" variant="danger" icon={<HiOutlineXMark />} disabledReason={ownDocument} onClick={() => need() && setRejecting(true)}>Rejeitar</Button>
            <Button size="sm" variant="outline" icon={<HiOutlineArchiveBox />} onClick={() => run('arquivar', aiAssistantApi.archiveDocument)}>Arquivar</Button>
            <Button size="sm" variant="outline" icon={<HiOutlineDocumentText />} loading={busy} onClick={openPdf}>Abrir PDF</Button>
            <Button size="sm" variant="outline" icon={<HiOutlineDocumentDuplicate />} onClick={newVersion}>Criar nova versão</Button>
            <Button size="sm" variant="outline" icon={<HiOutlineViewColumns />} onClick={compareVersions}>Comparar versões</Button>
          </ActionMenu>
        </div>
      </div>
      <Feedback msg={feedback ?? (docs.error ? { tone: 'error', text: `Não foi possível carregar o histórico: ${docs.error.message}` } : null)} />
      <DataTable columns={columns} rows={docs.data} loading={docs.isLoading} search={false} selectedKey={selected?.id ?? null} onRowClick={setSelected} />

      <ReasonDialog open={rejecting} onClose={() => setRejecting(false)} title="Rejeitar Documento" label="Motivo da rejeição (o documento volta ao autor para correcção)"
        confirmLabel="Rejeitar" loading={reject.isPending} onConfirm={(reason) => selected?.id && reason.length >= 3 && reject.mutate({ id: selected.id, reason })} />

      <Modal open={!!compare} onClose={() => setCompare(null)} size="xl" title="Comparar Versões" footer={<Button variant="outline" onClick={() => setCompare(null)}>Fechar</Button>}>
        {compare && (
          <>
            <p className="mb-3 text-sm text-muted">Versão {compare[1].versionNumber} ao lado da versão {compare[0].versionNumber}.</p>
            <div className="grid gap-3 md:grid-cols-2">
              {[compare[1], compare[0]].map((v) => (
                <div key={v.versionNumber}>
                  <h4 className="mb-1 text-sm font-semibold">Versão {v.versionNumber}</h4>
                  <pre className="max-h-[55vh] overflow-auto whitespace-pre-wrap rounded-lg border border-hairline p-3 text-xs">{v.generatedContent}</pre>
                </div>
              ))}
            </div>
          </>
        )}
      </Modal>
    </>
  );
}
