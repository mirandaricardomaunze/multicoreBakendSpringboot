/** "Nova Desmancha" — equivalente a gui/sector/BreakdownFormDialog.java. */
import { useMemo, useState } from 'react';
import { HiOutlineCheck, HiOutlinePlus, HiOutlineTrash } from 'react-icons/hi2';
import toast from 'react-hot-toast';
import { Button, Input, Modal, Select } from '@/components/ui';
import { useAction } from '@/hooks/api';
import { sectorButcheryApi } from '@/api/modules/sectorButchery';
import { companyId, requestKey } from '@/api/modules/sectorLookups';
import type { BreakdownTemplateDTO, CarcassBreakdownDTO, ProductDTO } from '@/contracts/generated';
import { fmtNumber } from '@/lib/format';
import { EntitySelect, parseNum, useProducts, useSalesWarehouses } from '@/components/sector/shared';

interface CutRow { product: ProductDTO; kg: string; expected: number | null }

export const productLabel = (p: ProductDTO) => `${p.name ?? ''}${p.sku ? ` · ${p.sku}` : ''}`;

export function BreakdownForm({ templates, onClose, onPosted }: {
  templates: BreakdownTemplateDTO[]; onClose: () => void; onPosted: (b: CarcassBreakdownDTO) => void;
}) {
  const products = useProducts();
  const warehouses = useSalesWarehouses();
  const tracked = useMemo(() => (products.data ?? []).filter((p) => p.stockTracked), [products.data]);
  const active = useMemo(() => templates.filter((t) => t.active), [templates]);

  const [templateId, setTemplateId] = useState<number | null>(null);
  const [sourceId, setSourceId] = useState<number | null>(null);
  const [warehouseId, setWarehouseId] = useState<number | null>(null);
  const [inputKg, setInputKg] = useState('');
  const [inputCost, setInputCost] = useState('');
  const [reference, setReference] = useState('');
  const [cuts, setCuts] = useState<CutRow[]>([]);
  const [extraId, setExtraId] = useState<number | null>(null);
  const [key] = useState(() => `DM-${requestKey()}`);

  const whId = warehouseId ?? warehouses.data?.[0]?.id ?? null;
  const template = active.find((t) => t.id === templateId) ?? null;

  const chooseTemplate = (id: number | null) => {
    setTemplateId(id);
    const t = active.find((x) => x.id === id);
    if (!t) return;
    setSourceId(t.sourceProductId ?? null);
    setCuts((t.lines ?? []).flatMap((l) => {
      const p = tracked.find((x) => x.id === l.productId);
      return p ? [{ product: p, kg: '', expected: l.expectedYieldPct ?? null }] : [];
    }));
  };

  const addCut = () => {
    const p = tracked.find((x) => x.id === extraId);
    if (!p || cuts.some((c) => c.product.id === p.id)) return;
    setCuts([...cuts, { product: p, kg: '', expected: null }]);
    setExtraId(null);
  };

  const input = parseNum(inputKg) ?? 0;
  const output = cuts.reduce((a, c) => a + (parseNum(c.kg) ?? 0), 0);
  const loss = input - output;
  const lossPct = input === 0 ? 0 : Math.round((loss * 1000) / input) / 10;
  const tolerance = template?.lossTolerancePct ?? null;
  const over = loss < 0 || (tolerance != null && lossPct > Number(tolerance));

  const post = useAction(sectorButcheryApi.post, {
    success: (r) => `Desmancha ${r.number} registada: perda de ${r.lossPct == null ? '—' : `${Number(r.lossPct).toFixed(1).replace('.', ',')}%`}.`,
    invalidate: [['sector', 'butchery']], onSuccess: onPosted,
  });

  const submit = () => {
    if (!sourceId) return toast.error('Escolha a carcaça.');
    if (input <= 0) return toast.error('Indique o peso da carcaça.');
    if (!whId) return toast.error('Crie um armazém de vendas antes de registar desmanchas.');
    const lines = cuts.map((c) => ({ productId: c.product.id, kg: parseNum(c.kg) ?? 0 })).filter((l) => l.kg > 0);
    if (!lines.length) return toast.error('Indique o peso de pelo menos um corte.');
    post.mutate({
      companyId: companyId(), warehouseId: whId, templateId: template?.id ?? null, sourceProductId: sourceId,
      inputKg: input, inputCost: inputCost.trim() ? parseNum(inputCost) : null, reference: reference.trim(), notes: null,
      lines, requestKey: key,
    });
  };

  return (
    <Modal open onClose={onClose} title="Nova Desmancha" size="lg"
      footer={<><Button variant="outline" onClick={onClose}>Cancelar</Button><Button icon={<HiOutlineCheck />} loading={post.isPending} onClick={submit}>Registar Desmancha</Button></>}>
      <p className="mb-3 text-sm text-muted">Carcaça em cortes, com custo por kg.</p>
      <div className="form-flow">
        <Select label="Modelo de desmancha" value={templateId ?? ''} onChange={(e) => chooseTemplate(e.target.value ? Number(e.target.value) : null)}
          placeholder="Sem modelo (cortes livres)" options={active.map((t) => ({ value: t.id!, label: `${t.name} · ${t.sourceProductName ?? ''}` }))} />
        <EntitySelect label="Carcaça" required placeholder="Escolher carcaça…" items={tracked} getId={(p) => p.id} getLabel={productLabel}
          value={sourceId} onChange={setSourceId} />
        <EntitySelect label="Armazém" items={warehouses.data} getId={(w) => w.id} getLabel={(w) => w.name ?? ''} value={whId} onChange={setWarehouseId} />
        <Input label="Peso da carcaça (kg)" required inputMode="decimal" hint="Pese na balança antes de cortar" value={inputKg} onChange={(e) => setInputKg(e.target.value)} />
        <Input label="Custo total da carcaça (MT)" inputMode="decimal" hint="Vazio = preço de custo da carcaça x peso" value={inputCost} onChange={(e) => setInputCost(e.target.value)} />
        <Input label="Referência (guia do matadouro, fornecedor)" value={reference} onChange={(e) => setReference(e.target.value)} />
      </div>

      <h4 className="mb-2 mt-4 text-sm font-semibold">Cortes obtidos</h4>
      <div className="mb-2 flex gap-2">
        <EntitySelect containerClassName="flex-1" placeholder="Acrescentar corte…" items={tracked} getId={(p) => p.id} getLabel={productLabel}
          value={extraId} onChange={setExtraId} />
        <Button variant="outline" icon={<HiOutlinePlus />} onClick={addCut} disabled={!extraId}>Acrescentar</Button>
      </div>
      <div className="overflow-x-auto rounded-lg border border-hairline">
        <table className="min-w-full text-sm">
          <thead className="bg-thead text-xs uppercase text-muted">
            <tr><th className="px-3 py-2 text-left">Corte</th><th className="px-3 py-2 text-right">Peso (kg)</th><th className="px-3 py-2 text-right">Esperado</th><th /></tr>
          </thead>
          <tbody className="divide-y divide-hairline">
            {cuts.length === 0 && <tr><td colSpan={4} className="px-3 py-4 text-center text-muted">Escolha um modelo ou acrescente cortes.</td></tr>}
            {cuts.map((c, i) => (
              <tr key={c.product.id}>
                <td className="px-3 py-1.5">{c.product.name}</td>
                <td className="px-3 py-1.5"><Input className="text-right" inputMode="decimal" value={c.kg}
                  onChange={(e) => setCuts(cuts.map((x, j) => (j === i ? { ...x, kg: e.target.value } : x)))} /></td>
                <td className="px-3 py-1.5 text-right">{c.expected == null ? '—' : `${fmtNumber(c.expected)}%`}</td>
                <td className="px-2 text-right"><Button size="xs" variant="ghost" icon={<HiOutlineTrash />} onClick={() => setCuts(cuts.filter((_, j) => j !== i))} aria-label="Retirar" /></td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
      <p className={`mt-2 text-sm font-semibold ${over ? 'text-red-600' : 'text-emerald-600'}`}>
        Cortes {fmtNumber(output)} kg · Perda {fmtNumber(loss)} kg ({String(lossPct).replace('.', ',')}%)
        {tolerance != null ? ` · Tolerância ${fmtNumber(tolerance)}%` : ''}
        {loss < 0 ? ' · os cortes pesam mais do que a carcaça' : ''}
      </p>
    </Modal>
  );
}
