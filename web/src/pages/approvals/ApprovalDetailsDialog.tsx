/** Dossiê executivo de decisão — ApprovalDetailsDialog do desktop (aprovar com confirmação / rejeitar com motivo). */
import { useState } from 'react';
import { HiOutlineCheckCircle, HiOutlineXCircle } from 'react-icons/hi2';
import { Badge, Button, Card, ConfirmDialog, Modal, ReasonDialog, Tabs } from '@/components/ui';
import { useAction } from '@/hooks/api';
import { useSelfApproval } from '@/hooks/useAccess';
import { approvalsApi } from '@/api/modules/approvals';
import type { ApprovalRequestDTO } from '@/contracts/generated';
import { fmtMoney } from '@/lib/format';
import { ApprovalDocumentDetailsView } from './ApprovalDocumentDetailsView';
import { humanRole, humanType } from './shared';

export function ApprovalDetailsDialog({ request, onClose }: { request: ApprovalRequestDTO | null; onClose: () => void }) {
  const [tab, setTab] = useState('doc');
  const [confirmApprove, setConfirmApprove] = useState(false);
  const [rejecting, setRejecting] = useState(false);
  const ownDocument = useSelfApproval()(request?.createdBy);
  const label = request ? `${humanType(request.documentType)} #${request.documentId}` : '';

  const approve = useAction(
    (r: ApprovalRequestDTO) => approvalsApi.approveRequest(r.id!, 'Aprovado via Central de Aprovações.'),
    {
      success: () => `${label} — pedido de aprovação aceite (${fmtMoney(request?.amount)}).`,
      invalidate: [['approvals']],
      onSuccess: () => { setConfirmApprove(false); onClose(); },
    },
  );
  const reject = useAction(
    ({ r, reason }: { r: ApprovalRequestDTO; reason: string }) => approvalsApi.rejectRequest(r.id!, reason),
    {
      success: () => `${label} — pedido de aprovação rejeitado.`,
      invalidate: [['approvals']],
      onSuccess: () => { setRejecting(false); onClose(); },
    },
  );

  if (!request) return null;
  const submitter = request.submitter?.trim() ? request.submitter : '—';

  return (
    <>
      <Modal open onClose={onClose} size="lg"
        title={<div><div>{humanType(request.documentType)} #{request.documentId}</div>
          <div className="text-xs font-normal text-muted">Pedido de Aprovação #{request.id} • Submetido por {submitter}</div></div>}
        footer={<>
          <Button variant="outline" onClick={onClose}>Fechar</Button>
          <Button variant="danger" icon={<HiOutlineXCircle />} disabledReason={ownDocument} onClick={() => setRejecting(true)}>Rejeitar</Button>
          <Button icon={<HiOutlineCheckCircle />} disabledReason={ownDocument} onClick={() => setConfirmApprove(true)}>Aprovar Documento</Button>
        </>}>
        <div className="mb-4 flex flex-wrap items-center gap-4">
          <span className="text-2xl font-bold text-emerald-600">{fmtMoney(request.amount ?? 0)}</span>
          <Badge tone="blue">Perfil Requerido: {humanRole(request.requiredRole ?? 'MANAGER')}</Badge>
        </div>
        {ownDocument && <p className="mb-3 text-sm text-amber-600">{ownDocument}</p>}
        <Tabs active={tab} onChange={setTab} tabs={[{ id: 'doc', label: 'Artigos & Documento' }, { id: 'just', label: 'Parecer & Justificação' }]} />
        {tab === 'doc' ? <ApprovalDocumentDetailsView request={request} /> : (
          <Card title="Descrição do Solicitante e Parecer do Circuito de Aprovação">
            <p className="whitespace-pre-wrap text-sm">{request.description || 'Sem justificação registada.'}</p>
          </Card>
        )}
      </Modal>

      <ConfirmDialog open={confirmApprove} onClose={() => setConfirmApprove(false)} tone="primary" confirmLabel="Aprovar Agora"
        title="Confirmar Aprovação" loading={approve.isPending} onConfirm={() => approve.mutate(request)}
        message={<>Tem a certeza de que deseja aprovar o documento {humanType(request.documentType)} #{request.documentId} no montante de {fmtMoney(request.amount)}?<br /><br />
          Esta decisão é autoritativa e aplicará os movimentos correspondentes no sistema.</>} />

      <ReasonDialog open={rejecting} onClose={() => setRejecting(false)} title={`Rejeitar Documento — ${humanType(request.documentType)} #${request.documentId}`}
        label="Motivo da rejeição" confirmLabel="Rejeitar" loading={reject.isPending} onConfirm={(reason) => reject.mutate({ r: request, reason })} />
    </>
  );
}
