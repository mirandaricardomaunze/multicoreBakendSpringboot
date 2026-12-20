/** Colunas dos Documentos + Modelo do Documento — ConfigDocumentColumns* / ConfigDocumentTemplate* do desktop. */
import { useEffect, useState } from 'react';
import { HiOutlineCheck, HiOutlineEye } from 'react-icons/hi2';
import { Button, Card, Checkbox, ErrorState, Input, Loading, Select, Textarea } from '@/components/ui';
import { useAction, useApi } from '@/hooks/api';
import { openBlob } from '@/api/http';
import { documentConfigApi } from '@/api/modules/config';
import type { DocumentBankAccountDTO, DocumentColumnsDTO, DocumentLogoPosition, DocumentTemplateDTO, DocumentType } from '@/contracts/generated';

const DOC_TYPES: Array<{ value: DocumentType; label: string }> = [
  { value: 'COMMERCIAL', label: 'Documentos Comerciais' }, { value: 'POS_RECEIPT', label: 'Recibo POS' },
];
const COLUMNS: Array<[keyof Omit<DocumentColumnsDTO, 'footer'>, string]> = [
  ['barcode', 'Código de Barras'], ['reference', 'Referência'], ['description', 'Descrição'], ['expiry', 'Validade'],
  ['quantity', 'Quantidade'], ['packages', 'Embalagens'], ['boxes', 'Caixas'], ['boxPercentage', '% da Caixa'],
  ['unitPrice', 'Preço Unitário'], ['tax', 'IVA'], ['subtotal', 'Subtotal'],
];
type Flags = Omit<DocumentColumnsDTO, 'footer'>;
const preset = (v: boolean[]): Flags => Object.fromEntries(COLUMNS.map(([k], i) => [k, v[i]])) as unknown as Flags;
const PRESETS: Array<[string, Flags]> = [
  ['Comercial Executivo', preset([false, true, true, false, true, false, false, false, true, true, true])],
  ['Logístico / Armazém', preset([true, true, true, true, true, true, true, true, false, false, true])],
  ['Todas as Colunas', preset(Array(11).fill(true))],
];
const LOGO: Array<{ value: DocumentLogoPosition; label: string }> = [
  { value: 'LEFT', label: 'Esquerda' }, { value: 'CENTER', label: 'Centro' }, { value: 'RIGHT', label: 'Direita' },
];
const HEX = /^#[0-9A-Fa-f]{6}$/;
const blank = (s?: string | null) => (s?.trim() ? s.trim() : null);

export function DocumentsTab() {
  const [docType, setDocType] = useState<DocumentType>('COMMERCIAL');
  const label = DOC_TYPES.find((d) => d.value === docType)!.label;
  return (
    <div className="space-y-4">
      <div className="flex items-center gap-2">
        <span className="text-sm text-slate-600 dark:text-slate-300">Tipo de documento:</span>
        <Select value={docType} onChange={(e) => setDocType(e.target.value as DocumentType)} options={DOC_TYPES} className="w-64" />
      </div>
      <ColumnsCard key={`c-${docType}`} docType={docType} label={label} />
      <TemplateCard key={`t-${docType}`} docType={docType} label={label} />
    </div>
  );
}

function ColumnsCard({ docType, label }: { docType: DocumentType; label: string }) {
  const q = useApi(['config', 'doc-columns', docType], () => documentConfigApi.getColumns(docType));
  const [form, setForm] = useState<DocumentColumnsDTO | null>(null);
  useEffect(() => { if (q.data) setForm({ ...q.data, footer: q.data.footer ?? '' }); }, [q.data]);
  const save = useAction((f: DocumentColumnsDTO) => documentConfigApi.save(docType, { ...f, footer: blank(f.footer) }),
    { success: `Colunas e rodapé do documento ${label} guardados.`, invalidate: [['config', 'doc-columns'], ['config', 'audit']] });

  return (
    <Card title="Colunas Visíveis nos Documentos">
      {q.isLoading ? <Loading /> : q.error ? <ErrorState error={q.error} onRetry={() => q.refetch()} /> : form && (
        <div className="space-y-4">
          <p className="text-sm text-slate-600 dark:text-slate-300">Escolha que colunas aparecem na tabela de linhas da <b>Fatura</b>, <b>Encomenda</b>, <b>Nota de Crédito</b> e <b>Guia de Remessa</b>. A configuração é por empresa e não altera totais nem IVA — apenas a presença visual das colunas.</p>
          <div className="flex flex-wrap items-center gap-2">
            <span className="text-xs text-muted">Predefinições:</span>
            {PRESETS.map(([name, flags]) => <Button key={name} size="xs" variant="outline" onClick={() => setForm({ ...form, ...flags })}>{name}</Button>)}
          </div>
          <div className="grid grid-cols-1 gap-2 sm:grid-cols-2">
            {COLUMNS.map(([k, l]) => <Checkbox key={k} label={l} checked={form[k]} onChange={(v) => setForm({ ...form, [k]: v })} />)}
          </div>
          <Input label="Comentário do recibo (rodapé) — só para Recibo POS" value={form.footer ?? ''} onChange={(e) => setForm({ ...form, footer: e.target.value })} />
          <div className="flex justify-end"><Button variant="success" icon={<HiOutlineCheck />} loading={save.isPending} onClick={() => save.mutate(form)}>Guardar</Button></div>
        </div>
      )}
    </Card>
  );
}

function TemplateCard({ docType, label }: { docType: DocumentType; label: string }) {
  const q = useApi(['config', 'doc-template', docType], () => documentConfigApi.getTemplate(docType));
  const [color, setColor] = useState('');
  const [logo, setLogo] = useState<DocumentLogoPosition>('LEFT');
  const [notes, setNotes] = useState('');
  const [banks, setBanks] = useState<DocumentBankAccountDTO[]>([{}, {}, {}]);
  const [qr, setQr] = useState(true);
  const [previewBusy, setPreviewBusy] = useState(false);

  const apply = (dto: DocumentTemplateDTO) => {
    setColor(dto.accentColor ?? '');
    setLogo(dto.logoPosition ?? 'LEFT');
    setNotes(dto.notes ?? '');
    const b = dto.bankAccounts ?? [];
    setBanks([0, 1, 2].map((i) => ({ bankName: b[i]?.bankName ?? '', holder: b[i]?.holder ?? '', accountNumber: b[i]?.accountNumber ?? '' })));
    setQr(dto.showQrCode);
  };
  useEffect(() => { if (q.data) apply(q.data); }, [q.data]);

  const toDto = (): DocumentTemplateDTO => ({
    accentColor: blank(color), logoPosition: logo, notes: blank(notes), showQrCode: qr,
    bankAccounts: banks
      .map((b) => ({ bankName: blank(b.bankName), holder: blank(b.holder), accountNumber: blank(b.accountNumber) }))
      .filter((b) => b.bankName || b.holder || b.accountNumber),
  });
  const save = useAction(() => documentConfigApi.saveTemplate(docType, toDto()),
    { success: `Modelo de ${label} guardado.`, invalidate: [['config', 'audit']], onSuccess: (saved) => saved && apply(saved) });
  const preview = async () => {
    setPreviewBusy(true);
    try { await openBlob(documentConfigApi.previewTemplate(toDto())); } catch { /* erro mostrado pelo openBlob/toast */ } finally { setPreviewBusy(false); }
  };
  const setBank = (i: number, k: keyof DocumentBankAccountDTO, v: string) => setBanks(banks.map((b, j) => (j === i ? { ...b, [k]: v } : b)));

  return (
    <Card title="Modelo do Documento">
      {q.isLoading ? <Loading /> : q.error ? <ErrorState error={q.error} onRetry={() => q.refetch()} /> : (
        <div className="space-y-4">
          <div className="flex flex-wrap items-end gap-3">
            <Input label="Cor de destaque (#RRGGBB)" value={color} onChange={(e) => setColor(e.target.value)} containerClassName="w-48"
              error={color.trim() && !HEX.test(color.trim()) ? 'Formato #RRGGBB' : undefined} />
            <span className="mb-1 inline-block h-9 w-9 rounded border border-slate-300" style={{ background: HEX.test(color.trim()) ? color.trim() : 'transparent' }} />
            <span className="mb-2 text-xs text-muted">Vazio = cor do tema. O texto branco tem de se ler (contraste 4,5:1).</span>
          </div>
          <Select label="Posição do logótipo" value={logo} onChange={(e) => setLogo(e.target.value as DocumentLogoPosition)} options={LOGO} containerClassName="max-w-xs" />
          <Textarea label="Notas (até 500 caracteres)" maxLength={500} value={notes} onChange={(e) => setNotes(e.target.value)} />
          <div>
            <div className="mb-1 text-xs font-medium text-slate-600 dark:text-slate-300">Dados bancários (até 3 contas)</div>
            <div className="space-y-2">
              {banks.map((b, i) => (
                <div key={i} className="grid grid-cols-1 gap-2 sm:grid-cols-3">
                  <Input placeholder="Banco" value={b.bankName ?? ''} onChange={(e) => setBank(i, 'bankName', e.target.value)} />
                  <Input placeholder="Titular" value={b.holder ?? ''} onChange={(e) => setBank(i, 'holder', e.target.value)} />
                  <Input placeholder="NIB / IBAN" value={b.accountNumber ?? ''} onChange={(e) => setBank(i, 'accountNumber', e.target.value)} />
                </div>
              ))}
            </div>
          </div>
          <Checkbox label="Mostrar QR code de consulta quando existir" checked={qr} onChange={setQr} />
          <div className="flex justify-end gap-2">
            <Button variant="outline" icon={<HiOutlineEye />} loading={previewBusy} onClick={preview}>Pré-visualizar</Button>
            <Button variant="success" icon={<HiOutlineCheck />} loading={save.isPending} onClick={() => save.mutate()}>Guardar modelo</Button>
          </div>
        </div>
      )}
    </Card>
  );
}
