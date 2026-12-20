/**
 * Impressão de documentos sensíveis — equivalente a SensitivePrintCoordinator do desktop.
 * A primeira via usa o endpoint normal; as seguintes exigem a autorização presencial de outro gerente/administrador.
 */
import { useState } from 'react';
import toast from 'react-hot-toast';
import { HiOutlinePrinter } from 'react-icons/hi2';
import { Button, Input, Modal } from '@/components/ui';
import { errorText, openBlob } from '@/api/http';
import { posApi } from '@/api/modules/pos';
import { useSession } from '@/auth/session';
import type { DocumentPrintStatusDTO, SensitiveDocumentType } from '@/contracts/generated';

interface Pending {
  type: SensitiveDocumentType; documentId: number; label: string; status: DocumentPrintStatusDTO; after?: () => void;
}

export function useSensitivePrint() {
  const username = useSession((s) => s.username);
  const [pending, setPending] = useState<Pending | null>(null);
  const [form, setForm] = useState({ approver: '', password: '', reason: '' });
  const [busy, setBusy] = useState(false);

  async function print(type: SensitiveDocumentType, documentId: number, label: string, firstPrint: () => Promise<Blob>, after?: () => void) {
    let status: DocumentPrintStatusDTO;
    try {
      status = await posApi.getPrintStatus(type, documentId);
    } catch (e) {
      toast.error(`Impressão não disponível: ${errorText(e)}`);
      return;
    }
    if (!status || !status.printCount) {
      try {
        await openBlob(firstPrint());
        after?.();
      } catch (e) {
        toast.error(`Não foi possível imprimir: ${errorText(e)}`);
      }
      return;
    }
    setForm({ approver: '', password: '', reason: '' });
    setPending({ type, documentId, label, status, after });
  }

  async function authorize() {
    if (!pending) return;
    const approver = form.approver.trim();
    if (!approver) return toast.error('Informe o utilizador autorizador.');
    if (username && approver.toLowerCase() === username.toLowerCase()) {
      return toast.error('A reimpressão exige autorização presencial de outro utilizador (gerente ou administrador). Não pode autorizar a sua própria reimpressão.');
    }
    if (!form.password) return toast.error('Informe a senha do autorizador.');
    if (!form.reason.trim()) return toast.error('Indique o motivo da reimpressão.');
    setBusy(true);
    try {
      await openBlob(posApi.reprint(pending.type, pending.documentId, {
        approverUsername: approver, approverPassword: form.password, reason: form.reason.trim(), terminalName: 'POSTO-WEB',
      }));
      pending.after?.();
      setPending(null);
    } catch (e) {
      toast.error(`Não foi possível imprimir: ${errorText(e)}`);
    } finally {
      setBusy(false);
    }
  }

  const dialog = (
    <Modal open={!!pending} onClose={() => setPending(null)} title="Autorizar Reimpressão" size="sm"
      footer={<><Button variant="outline" onClick={() => setPending(null)}>Cancelar</Button>
        <Button icon={<HiOutlinePrinter />} loading={busy} onClick={authorize}>Autorizar e Reimprimir</Button></>}>
      <p className="mb-3 text-sm text-muted">A nova via ficará marcada e registada na auditoria.</p>
      <div className="form-flow">
        <Input label="Documento" value={pending?.label ?? ''} readOnly />
        <Input label="Vias já emitidas" value={String(pending?.status.printCount ?? 0)} readOnly />
        <Input label="Outro gerente/administrador" autoFocus value={form.approver} onChange={(e) => setForm({ ...form, approver: e.target.value })} />
        <Input label="Senha" type="password" autoComplete="off" value={form.password} onChange={(e) => setForm({ ...form, password: e.target.value })} />
        <Input label="Motivo da reimpressão" value={form.reason} onChange={(e) => setForm({ ...form, reason: e.target.value })} />
      </div>
    </Modal>
  );

  return { print, dialog };
}
