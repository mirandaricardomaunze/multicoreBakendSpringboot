/**
 * Fluxo de impressão de documentos sensíveis — SensitivePrintCoordinator do desktop.
 * 1.ª via pelo endpoint normal; vias seguintes exigem autorização de outro gerente/administrador.
 */
import { useState } from 'react';
import toast from 'react-hot-toast';
import { Button, FormGrid, Input, Modal } from '@/components/ui';
import { errorText, openBlob } from '@/api/http';
import { approvalsApi } from '@/api/modules/approvals';
import { useSession } from '@/auth/session';
import type { DocumentPrintStatusDTO, SensitiveDocumentType } from '@/contracts/generated';

interface PrintTarget { type: SensitiveDocumentType; documentId: number; label: string; firstPrint: () => Promise<Blob> }

export function useSensitivePrint() {
  const [target, setTarget] = useState<PrintTarget | null>(null);
  const [status, setStatus] = useState<DocumentPrintStatusDTO | null>(null);
  const [busy, setBusy] = useState(false);

  const print = async (t: PrintTarget) => {
    setBusy(true);
    try {
      const s = await approvalsApi.getPrintStatus(t.type, t.documentId);
      if (!s || !s.printCount) {
        await openBlob(t.firstPrint());
      } else {
        setTarget(t);
        setStatus(s);
      }
    } catch (e) {
      toast.error(errorText(e));
    } finally {
      setBusy(false);
    }
  };

  const dialog = (
    <ReprintDialog target={target} status={status} onClose={() => { setTarget(null); setStatus(null); }} />
  );
  return { print, busy, dialog };
}

function ReprintDialog({ target, status, onClose }: { target: PrintTarget | null; status: DocumentPrintStatusDTO | null; onClose: () => void }) {
  const loggedUser = useSession((s) => s.username);
  const [username, setUsername] = useState('');
  const [password, setPassword] = useState('');
  const [reason, setReason] = useState('');
  const [error, setError] = useState('');
  const [loading, setLoading] = useState(false);

  const close = () => { setUsername(''); setPassword(''); setReason(''); setError(''); onClose(); };

  const submit = async () => {
    if (!target) return;
    const approver = username.trim();
    if (!approver) return setError('Informe o utilizador autorizador.');
    if (loggedUser && approver.toLowerCase() === loggedUser.toLowerCase()) {
      return setError('A reimpressão exige autorização presencial de outro utilizador (gerente ou administrador). Não pode autorizar a sua própria reimpressão.');
    }
    if (!password) return setError('Informe a senha do autorizador.');
    if (!reason.trim()) return setError('Indique o motivo da reimpressão.');
    setLoading(true);
    try {
      await openBlob(approvalsApi.reprint(target.type, target.documentId, {
        approverUsername: approver, approverPassword: password, reason: reason.trim(), terminalName: 'POSTO-WEB',
      }));
      close();
    } catch (e) {
      setError(errorText(e));
    } finally {
      setLoading(false);
    }
  };

  return (
    <Modal open={!!target} onClose={close} title="Autorizar Reimpressão" size="sm"
      footer={<><Button variant="outline" onClick={close}>Cancelar</Button><Button loading={loading} onClick={submit}>Autorizar e Reimprimir</Button></>}>
      <p className="mb-3 text-sm text-muted">A nova via ficará marcada e registada na auditoria.</p>
      <FormGrid>
        <Input label="Documento" value={target?.label ?? '—'} readOnly />
        <Input label="Vias já emitidas" value={String(status?.printCount ?? 0)} readOnly />
        <Input label="Outro gerente/administrador" value={username} onChange={(e) => setUsername(e.target.value)} autoComplete="off" />
        <Input label="Senha" type="password" value={password} onChange={(e) => setPassword(e.target.value)} autoComplete="new-password" />
        <Input label="Motivo da reimpressão" value={reason} onChange={(e) => setReason(e.target.value)} />
      </FormGrid>
      {error && <p className="mt-3 text-sm text-red-600">{error}</p>}
    </Modal>
  );
}
