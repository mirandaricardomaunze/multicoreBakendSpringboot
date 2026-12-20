/** Importar dados de outro ERP — gui/dataimport/** do desktop (modelo CSV, pré-visualização, confirmação). */
import { useRef, useState } from 'react';
import toast from 'react-hot-toast';
import { HiOutlineArrowDownTray, HiOutlineCheck, HiOutlineDocumentArrowUp } from 'react-icons/hi2';
import { Badge, Button, ConfirmDialog, DataTable, Select, type Column } from '@/components/ui';
import { useAction } from '@/hooks/api';
import { downloadBlob, errorText } from '@/api/http';
import { dataImportApi } from '@/api/modules/configDataImport';
import type { ImportPreviewDTO, ImportRowDTO, ImportRowStatus } from '@/contracts/generated';

const ENTITIES = [
  { path: 'clients', label: 'Clientes', slug: 'clientes', lower: 'clientes', object: 'os clientes' },
  { path: 'suppliers', label: 'Fornecedores', slug: 'fornecedores', lower: 'fornecedores', object: 'os fornecedores' },
  { path: 'products', label: 'Artigos', slug: 'artigos', lower: 'artigos', object: 'os artigos' },
  { path: 'opening-stock', label: 'Stock inicial', slug: 'stock-inicial', lower: 'stock inicial', object: 'o stock inicial' },
  { path: 'opening-receivables', label: 'Dívidas de clientes', slug: 'dividas-clientes', lower: 'dívidas de clientes', object: 'as dívidas de clientes' },
  { path: 'opening-payables', label: 'Dívidas a fornecedores', slug: 'dividas-fornecedores', lower: 'dívidas a fornecedores', object: 'as dívidas a fornecedores' },
];
const STATUS: Record<ImportRowStatus, [string, 'green' | 'blue' | 'slate' | 'red']> = {
  NOVO: ['NOVO', 'green'], ASSOCIADO: ['ASSOCIADO', 'blue'], JA_EXISTE: ['JÁ EXISTE', 'slate'], ERRO: ['ERRO', 'red'],
};
const count = (n: number, s: string, p: string) => `${n} ${n === 1 ? s : p}`;
const totals = (c: number, a: number, e: number) => `${count(c, 'novo', 'novos')}, ${count(a, 'associado', 'associados')}, ${count(e, 'já existente', 'já existentes')}`;

export function DataImportTab() {
  const [entityPath, setEntityPath] = useState(ENTITIES[0].path);
  const entity = ENTITIES.find((e) => e.path === entityPath)!;
  const [file, setFile] = useState<{ name: string; content: ArrayBuffer } | null>(null);
  const [preview, setPreview] = useState<ImportPreviewDTO | null>(null);
  const [busy, setBusy] = useState<'template' | 'preview' | null>(null);
  const [confirm, setConfirm] = useState(false);
  const input = useRef<HTMLInputElement>(null);

  const rows = preview?.rows ?? [];
  const n = (s: ImportRowStatus) => rows.filter((r) => r.status === s).length;
  const hasErrors = n('ERRO') > 0;

  const clear = (path = entityPath) => { setFile(null); setPreview(null); setEntityPath(path); };
  const template = async () => {
    setBusy('template');
    try { await downloadBlob(dataImportApi.template(entity.path), `modelo-${entity.slug}.csv`); toast.success('Modelo descarregado.'); }
    catch (e) { toast.error(`Não foi possível descarregar o modelo: ${errorText(e)}`); }
    finally { setBusy(null); }
  };
  const choose = async (f: File | undefined) => {
    if (!f) return;
    setBusy('preview');
    try {
      const content = await f.arrayBuffer();
      const p = await dataImportApi.preview(entity.path, content);
      setFile({ name: f.name, content });
      setPreview(p);
    } catch (e) { toast.error(`Não foi possível pré-visualizar o ficheiro: ${errorText(e)}`); }
    finally { setBusy(null); if (input.current) input.current.value = ''; }
  };
  const commit = useAction(() => dataImportApi.commit(entity.path, file?.name ?? null, file!.content), {
    success: (r) => `Importação de ${entity.lower} concluída: ${totals(r.created, r.associated, r.alreadyExisting)}.`,
    onSuccess: () => { setConfirm(false); clear(); },
  });

  const columns: Column<ImportRowDTO>[] = [
    { key: 'lineNumber', header: 'Linha', align: 'right' },
    { key: 'status', header: 'Estado', render: (r) => { const [l, t] = STATUS[r.status ?? 'NOVO']; return <Badge tone={t}>{l}</Badge>; } },
    { key: 'column', header: 'Coluna' },
    { key: 'message', header: 'Mensagem' },
  ];

  return (
    <div className="space-y-3">
      <h2 className="text-lg font-semibold">Importar dados de outro ERP</h2>
      <div className="flex flex-wrap items-end gap-2">
        <Select label="Entidade" value={entityPath} onChange={(e) => clear(e.target.value)} options={ENTITIES.map((e) => ({ value: e.path, label: e.label }))} containerClassName="w-64" />
        <div className="ml-auto flex flex-wrap gap-2">
          <Button variant="outline" icon={<HiOutlineArrowDownTray />} loading={busy === 'template'} onClick={template}>Descarregar modelo</Button>
          <Button variant="outline" icon={<HiOutlineDocumentArrowUp />} loading={busy === 'preview'} onClick={() => input.current?.click()}>Escolher ficheiro</Button>
          <Button icon={<HiOutlineCheck />} disabled={!preview || hasErrors} onClick={() => setConfirm(true)}>Confirmar importação</Button>
          <input ref={input} type="file" accept=".csv,text/csv" className="hidden" onChange={(e) => choose(e.target.files?.[0])} />
        </div>
      </div>
      <div className="rounded-lg border border-hairline bg-thead p-3 text-sm">
        {!preview || !file ? <span>{file === null && preview === null ? `Escolha a entidade, preencha o modelo e escolha o ficheiro CSV de ${entity.lower}.` : ''}</span> : (
          <div className="space-y-1">
            <div>Ficheiro <b>{file.name}</b>: {totals(n('NOVO'), n('ASSOCIADO'), n('JA_EXISTE'))}, {count(n('ERRO'), 'erro', 'erros')}.</div>
            {!!preview.extraColumns?.length && <div>Colunas ignoradas: {preview.extraColumns.join(', ')}.</div>}
            {!!preview.categoriesToCreate?.length && <div>Categorias a criar: {preview.categoriesToCreate.join(', ')}.</div>}
            <div className={hasErrors ? 'text-red-600' : 'text-emerald-600'}>{hasErrors ? 'Corrija os erros no ficheiro e volte a escolhê-lo: com erros nada é gravado.' : 'Sem erros: pode confirmar a importação.'}</div>
          </div>
        )}
      </div>
      <DataTable columns={columns} rows={rows} rowKey={(r, i) => `${r.lineNumber}-${i}`} searchPlaceholder="Pesquisar linhas…" />
      <ConfirmDialog open={confirm} onClose={() => setConfirm(false)} title="Confirmar importação" tone="primary" confirmLabel="Importar" loading={commit.isPending}
        message={`Gravar ${entity.object} do ficheiro "${file?.name}" na empresa activa?`} onConfirm={() => commit.mutate()} />
    </div>
  );
}
