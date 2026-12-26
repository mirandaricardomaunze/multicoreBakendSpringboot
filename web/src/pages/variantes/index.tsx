/**
 * Variantes — equivalente a gui/sector/VariantsPanel.java (SectorModules.addVariants).
 * Famílias à esquerda; à direita a grelha de stock da família (linhas = 1.º atributo, colunas = 2.º atributo).
 */
import { useMemo, useState } from 'react';
import {
  HiArrowPath, HiOutlineArchiveBox, HiOutlineExclamationTriangle, HiOutlinePlus, HiOutlineSquare3Stack3D, HiOutlineSwatch,
  HiOutlineTableCells, HiOutlineTag,
} from 'react-icons/hi2';
import { Button, Card, DataTable, EmptyState, ErrorState, Input, KpiCard, KpiGrid, Modal, PageHeader, type Column, ActionMenu, useRevealDetail } from '@/components/ui';
import { useAction, useApi } from '@/hooks/api';
import { sectorVariantsApi } from '@/api/modules/sectorVariants';
import { companyId } from '@/api/modules/sectorLookups';
import type { CreateVariantFamilyRequest, VariantDTO, VariantFamilyDTO } from '@/contracts/generated';
import { fmtInt, fmtMoney, fmtNumber } from '@/lib/format';
import { parseNum, sum, useProducts } from '@/components/sector/shared';
import { SearchPicker, productItems } from '@/components/sector/SearchPicker';

const KEY = ['sector', 'variants'];

/** VariantsPanel.split */
function split(text: string): string[] {
  return text.split(/[,;]/).map((s) => s.trim()).filter(Boolean);
}

export default function VariantesPage() {
  const families = useApi([...KEY, 'families'], sectorVariantsApi.families);
  const [selectedId, setSelectedId] = useState<number | null>(null);
  const detailGrid = useRevealDetail(selectedId);
  const [creating, setCreating] = useState(false);
  const [adding, setAdding] = useState(false);
  const [pricing, setPricing] = useState(false);
  const all = families.data ?? [];
  const selected = all.find((f) => f.id === selectedId) ?? null;
  const variants = all.flatMap((f) => f.variants ?? []);
  const busy = families.isLoading;

  const columns: Column<VariantFamilyDTO>[] = [
    { key: 'name', header: 'Família' },
    { key: 'skuPrefix', header: 'Prefixo' },
    { key: 'attrs', header: 'Atributos', value: (f) => `${f.attribute1 ?? ''}${f.attribute2 ? ` × ${f.attribute2}` : ''}`, render: (f) => `${f.attribute1 ?? ''}${f.attribute2 ? ` × ${f.attribute2}` : ''}` },
    { key: 'count', header: 'Variantes', align: 'right', value: (f) => f.variants?.length ?? 0, render: (f) => fmtInt(f.variants?.length ?? 0) },
    { key: 'totalStock', header: 'Stock total', align: 'right', render: (f) => fmtNumber(f.totalStock) },
  ];

  return (
    <>
      <PageHeader title="Variantes" icon={<HiOutlineSwatch />}
        subtitle="Tamanho, cor, espessura ou sabor do mesmo artigo: um código, preço e stock por combinação, numa só grelha." />
      <KpiGrid>
        <KpiCard label="Famílias" hint="Artigos com variantes" tone="blue" icon={<HiOutlineTableCells />} value={busy ? '…' : fmtInt(all.length)} />
        <KpiCard label="Variantes" hint="Combinações à venda" tone="slate" icon={<HiOutlineSquare3Stack3D />} value={busy ? '…' : fmtInt(variants.length)} />
        <KpiCard label="Sem stock" hint="Combinações a zero" tone="red" icon={<HiOutlineExclamationTriangle />} value={busy ? '…' : fmtInt(variants.filter((v) => (v.stock ?? 0) <= 0).length)} />
        <KpiCard label="Stock total" hint="Em todas as variantes" tone="green" icon={<HiOutlineArchiveBox />} value={busy ? '…' : fmtNumber(sum(all, (f) => f.totalStock))} />
      </KpiGrid>

      <div ref={detailGrid} className="grid gap-4 xl:grid-cols-[minmax(0,5fr)_minmax(0,7fr)]">
        <div>
          {families.error ? <ErrorState error={families.error} onRetry={() => families.refetch()} /> : (
            <DataTable columns={columns} rows={all} loading={busy} searchPlaceholder="Família ou prefixo…"
              onRowClick={(f) => setSelectedId(f.id ?? null)} selectedKey={selectedId}
              toolbar={<>
                <Button variant="outline" icon={<HiArrowPath />} onClick={() => families.refetch()} aria-label="Actualizar" />
                <ActionMenu label="Acções">
                  <Button variant="outline" icon={<HiOutlineTag />} disabled={!selected} onClick={() => setPricing(true)}>Preço Único</Button>
                  <Button variant="outline" icon={<HiOutlineSquare3Stack3D />} disabled={!selected} onClick={() => setAdding(true)}>Acrescentar Valores</Button>
                </ActionMenu>
                <Button variant="success" icon={<HiOutlinePlus />} title="Cria um artigo por combinação de tamanho, cor, espessura ou sabor"
                  onClick={() => setCreating(true)}>Nova Família</Button>
              </>} />
          )}
        </div>
        <div>
          {selected ? <StockGrid family={selected} /> : (
            <Card><EmptyState title="Grelha de stock" description="Escolha uma família para ver o stock de cada tamanho e cor. As casas a zero ficam a vermelho." /></Card>
          )}
        </div>
      </div>

      {creating && <CreateFamilyModal onClose={() => setCreating(false)} onCreated={(f) => { setCreating(false); setSelectedId(f.id ?? null); }} />}
      {adding && selected && <AddValuesModal family={selected} onClose={() => setAdding(false)} />}
      {pricing && selected && <PriceModal family={selected} onClose={() => setPricing(false)} />}
    </>
  );
}

function StockGrid({ family }: { family: VariantFamilyDTO }) {
  const vs = family.variants ?? [];
  const rows = [...new Set(vs.map((v) => v.value1 ?? ''))];
  const cols = family.attribute2 ? [...new Set(vs.map((v) => v.value2 ?? ''))] : ['Stock'];
  const byKey = new Map<string, VariantDTO>();
  vs.forEach((v) => byKey.set(`${v.value1 ?? ''}|${v.value2 ?? 'Stock'}`, v));
  return (
    <Card title={`${family.name ?? ''}  ·  ${vs.length} variantes`}>
      <p className="mb-3 text-xs text-muted">
        Stock total {fmtNumber(family.totalStock)} · modelo {family.templateProductName ?? '—'} · passe o rato numa casa para ver o código e o preço
      </p>
      <div className="overflow-x-auto">
        <table className="min-w-full text-sm">
          <thead className="bg-thead text-xs uppercase text-muted">
            <tr>
              <th className="px-3 py-2 text-left">{family.attribute1}</th>
              {cols.map((c) => <th key={c} className="px-3 py-2 text-center">{c}</th>)}
            </tr>
          </thead>
          <tbody className="divide-y divide-hairline">
            {rows.map((r) => (
              <tr key={r}>
                <td className="px-3 py-2 font-medium">{r}</td>
                {cols.map((c) => {
                  const v = byKey.get(`${r}|${c}`);
                  if (!v) return <td key={c} className="px-3 py-2 text-center text-muted">—</td>;
                  const zero = (v.stock ?? 0) <= 0;
                  return (
                    <td key={c} title={`${v.sku ?? ''}  ·  ${fmtMoney(v.unitPrice)}`}
                      className={`px-3 py-2 text-center font-bold ${zero ? 'text-red-600' : ''}`}>{fmtNumber(v.stock ?? 0)}</td>
                  );
                })}
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    </Card>
  );
}

function CreateFamilyModal({ onClose, onCreated }: { onClose: () => void; onCreated: (f: VariantFamilyDTO) => void }) {
  const products = useProducts();
  const items = useMemo(() => productItems(products.data), [products.data]);
  const [name, setName] = useState('');
  const [prefix, setPrefix] = useState('');
  const [templateId, setTemplateId] = useState<number | null>(null);
  const [attr1, setAttr1] = useState('Tamanho');
  const [values1, setValues1] = useState('S, M, L, XL');
  const [attr2, setAttr2] = useState('Cor');
  const [values2, setValues2] = useState('Branco, Preto, Azul');
  const [errors, setErrors] = useState<Record<string, string>>({});

  const a = split(values1).length;
  const b = attr2.trim() ? Math.max(1, split(values2).length) : 1;
  const create = useAction((req: CreateVariantFamilyRequest) => sectorVariantsApi.create(req), {
    success: (f) => `${f?.variants?.length ?? 0} variantes de ${f?.name ?? ''} criadas.`, invalidate: [KEY], onSuccess: onCreated,
  });
  const submit = () => {
    const e: Record<string, string> = {};
    if (!name.trim()) e.name = 'Obrigatório.';
    if (!prefix.trim()) e.prefix = 'Obrigatório.';
    if (templateId == null) e.template = 'Escolha o artigo modelo.';
    setErrors(e);
    if (Object.keys(e).length) return;
    create.mutate({
      companyId: companyId(), name: name.trim(), skuPrefix: prefix.trim(), templateProductId: templateId,
      attribute1: attr1.trim(), values1: split(values1), attribute2: attr2.trim(), values2: split(values2),
    });
  };
  return (
    <Modal open onClose={onClose} title="Nova Família de Variantes" size="md"
      footer={<><Button variant="outline" onClick={onClose}>Cancelar</Button><Button loading={create.isPending} onClick={submit}>Criar Variantes</Button></>}>
      <div className="form-flow">
        <p className="text-xs text-muted">Um artigo por combinação</p>
        <Input label="Nome da família" required hint="Ex.: Camisa Polo, Varão nervurado, Bolo de festa" error={errors.name} value={name} onChange={(e) => setName(e.target.value)} />
        <Input label="Prefixo do código" required hint="Letras, números e hífen, ex.: POLO" error={errors.prefix} value={prefix} onChange={(e) => setPrefix(e.target.value)} />
        <SearchPicker label="Artigo modelo" required items={items} value={templateId} onChange={setTemplateId} error={errors.template}
          placeholder="Artigo modelo (preço, custo, IVA, categoria)" />
        <div className="form-flow">
          <Input label="Primeiro atributo" value={attr1} onChange={(e) => setAttr1(e.target.value)} />
          <Input label="Valores (separados por vírgula)" value={values1} onChange={(e) => setValues1(e.target.value)} />
          <Input label="Segundo atributo (opcional)" value={attr2} onChange={(e) => setAttr2(e.target.value)} />
          <Input label="Valores (separados por vírgula)" value={values2} onChange={(e) => setValues2(e.target.value)} />
        </div>
        <p className="text-xs text-muted">
          Vão ser criados {a * b} artigos, um por combinação, com códigos {prefix.trim() ? prefix.trim().toUpperCase() : 'PREFIXO'}-VALOR.
          Deixe o segundo atributo vazio para variantes de uma só dimensão (ex.: espessura do varão).
        </p>
      </div>
    </Modal>
  );
}

function AddValuesModal({ family, onClose }: { family: VariantFamilyDTO; onClose: () => void }) {
  const [values1, setValues1] = useState('');
  const [values2, setValues2] = useState('');
  const before = family.variants?.length ?? 0;
  const add = useAction(() => sectorVariantsApi.addValues(family.id!, { companyId: companyId(), values1: split(values1), values2: split(values2) }), {
    success: (f) => `${(f?.variants?.length ?? 0) - before} variantes novas criadas.`, invalidate: [KEY], onSuccess: onClose,
  });
  return (
    <Modal open onClose={onClose} title={`Acrescentar Valores a ${family.name ?? ''}`} size="sm"
      footer={<><Button variant="outline" onClick={onClose}>Cancelar</Button><Button loading={add.isPending} onClick={() => add.mutate()}>Guardar</Button></>}>
      <div className="form-flow">
        <p className="text-xs text-muted">Só as combinações que faltam são criadas</p>
        <Input label={`Novos valores de ${family.attribute1 ?? ''}`} value={values1} onChange={(e) => setValues1(e.target.value)} />
        <Input label={family.attribute2 ? `Novos valores de ${family.attribute2}` : '(família de um atributo)'} disabled={!family.attribute2}
          value={values2} onChange={(e) => setValues2(e.target.value)} />
      </div>
    </Modal>
  );
}

function PriceModal({ family, onClose }: { family: VariantFamilyDTO; onClose: () => void }) {
  const first = family.variants?.[0]?.unitPrice;
  const [price, setPrice] = useState(first != null ? String(first) : '');
  const [error, setError] = useState<string>();
  const save = useAction((v: number) => sectorVariantsApi.setPrice(family.id!, v), {
    success: `Preço actualizado nas variantes de ${family.name ?? ''}.`, invalidate: [KEY], onSuccess: onClose,
  });
  const submit = () => {
    const v = parseNum(price);
    if (v == null || v <= 0) return setError('Indique um preço positivo.');
    save.mutate(v);
  };
  return (
    <Modal open onClose={onClose} title={`Preço Único de ${family.name ?? ''}`} size="sm"
      footer={<><Button variant="outline" onClick={onClose}>Cancelar</Button><Button loading={save.isPending} onClick={submit}>Guardar</Button></>}>
      <div className="space-y-3">
        <p className="text-xs text-muted">O mesmo preço para as {family.variants?.length ?? 0} variantes</p>
        <Input label="Preço de venda (MT)" inputMode="decimal" error={error} value={price} onChange={(e) => setPrice(e.target.value)} autoFocus />
      </div>
    </Modal>
  );
}
