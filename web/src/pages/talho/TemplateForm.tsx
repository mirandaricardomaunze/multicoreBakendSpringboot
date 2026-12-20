/** Modelo de desmancha — equivalente a gui/sector/BreakdownTemplateDialog.java. */
import { useEffect, useMemo, useState } from 'react';
import { HiOutlinePlus, HiOutlineTrash } from 'react-icons/hi2';
import toast from 'react-hot-toast';
import { Button, Checkbox, Input, Modal } from '@/components/ui';
import { useAction } from '@/hooks/api';
import { sectorButcheryApi } from '@/api/modules/sectorButchery';
import { companyId } from '@/api/modules/sectorLookups';
import type { BreakdownTemplateDTO, ProductDTO } from '@/contracts/generated';
import { fmtNumber } from '@/lib/format';
import { EntitySelect, parseNum, useProducts } from '@/components/sector/shared';
import { productLabel } from './BreakdownForm';
import { warnAlreadyListed } from '@/components/domain/lines';

interface Line { product: ProductDTO; pct: string }

export function TemplateForm({ existing, onClose }: { existing: BreakdownTemplateDTO | null; onClose: () => void }) {
  const products = useProducts();
  const tracked = useMemo(() => (products.data ?? []).filter((p) => p.stockTracked), [products.data]);
  const [name, setName] = useState(existing?.name ?? '');
  const [sourceId, setSourceId] = useState<number | null>(existing?.sourceProductId ?? null);
  const [tolerance, setTolerance] = useState(existing?.lossTolerancePct != null ? String(existing.lossTolerancePct) : '8');
  const [active, setActive] = useState(existing ? existing.active : true);
  const [lines, setLines] = useState<Line[]>([]);
  const [extraId, setExtraId] = useState<number | null>(null);
  const [loaded, setLoaded] = useState(false);

  useEffect(() => {
    if (loaded || !products.data) return;
    setLines((existing?.lines ?? []).flatMap((l) => {
      const p = tracked.find((x) => x.id === l.productId);
      return p ? [{ product: p, pct: String(l.expectedYieldPct ?? 0) }] : [];
    }));
    setLoaded(true);
  }, [products.data, tracked, existing, loaded]);

  const total = lines.reduce((a, l) => a + (parseNum(l.pct) ?? 0), 0);

  const save = useAction(sectorButcheryApi.saveTemplate, {
    success: (r) => `Modelo '${r.name}' guardado.`, invalidate: [['sector', 'butchery']], onSuccess: onClose,
  });

  const add = () => {
    const p = tracked.find((x) => x.id === extraId);
    if (!p) return;
    if (lines.some((l) => l.product.id === p.id)) { warnAlreadyListed(p.name); setExtraId(null); return; }
    setLines([...lines, { product: p, pct: '0' }]);
    setExtraId(null);
  };

  const submit = () => {
    if (!name.trim()) return toast.error('Indique o nome do modelo.');
    if (!sourceId) return toast.error('Escolha a carcaça.');
    if (!lines.length) return toast.error('Acrescente pelo menos um corte.');
    save.mutate({
      id: existing?.id ?? null, companyId: companyId(), name: name.trim(), sourceProductId: sourceId,
      lossTolerancePct: parseNum(tolerance) ?? 0, active,
      lines: lines.map((l) => ({ productId: l.product.id, expectedYieldPct: parseNum(l.pct) ?? 0 })),
    });
  };

  return (
    <Modal open onClose={onClose} title={existing ? 'Editar Modelo' : 'Novo Modelo de Desmancha'} size="lg"
      footer={<><Button variant="outline" onClick={onClose}>Cancelar</Button><Button loading={save.isPending} onClick={submit}>Guardar</Button></>}>
      <p className="mb-3 text-sm text-muted">Cortes esperados de cada carcaça.</p>
      <div className="form-flow">
        <Input label="Nome do modelo" required hint="Ex.: Boi inteiro, Quarto traseiro, Porco" value={name} onChange={(e) => setName(e.target.value)} />
        <EntitySelect label="Carcaça" required placeholder="Escolher carcaça…" items={tracked} getId={(p) => p.id} getLabel={productLabel}
          value={sourceId} onChange={setSourceId} />
        <Input label="Perda aceite (%)" inputMode="decimal" value={tolerance} onChange={(e) => setTolerance(e.target.value)} />
        <div className="flex items-end pb-2"><Checkbox label="Modelo activo" checked={active} onChange={setActive} /></div>
      </div>
      <h4 className="mb-2 mt-4 text-sm font-semibold">Cortes e rendimento esperado</h4>
      <div className="mb-2 flex gap-2">
        <EntitySelect containerClassName="flex-1" placeholder="Acrescentar corte ao modelo…" items={tracked} getId={(p) => p.id} getLabel={productLabel}
          value={extraId} onChange={setExtraId} />
        <Button variant="outline" icon={<HiOutlinePlus />} onClick={add} disabled={!extraId}>Acrescentar</Button>
      </div>
      <div className="overflow-x-auto rounded-lg border border-hairline">
        <table className="min-w-full text-sm">
          <thead className="bg-thead text-xs uppercase text-muted">
            <tr><th className="px-3 py-2 text-left">Corte</th><th className="px-3 py-2 text-right">Rendimento esperado (%)</th><th /></tr>
          </thead>
          <tbody className="divide-y divide-hairline">
            {lines.length === 0 && <tr><td colSpan={3} className="px-3 py-4 text-center text-muted">Sem cortes.</td></tr>}
            {lines.map((l, i) => (
              <tr key={l.product.id}>
                <td className="px-3 py-1.5">{l.product.name}</td>
                <td className="px-3 py-1.5"><Input className="text-right" inputMode="decimal" value={l.pct}
                  onChange={(e) => setLines(lines.map((x, j) => (j === i ? { ...x, pct: e.target.value } : x)))} /></td>
                <td className="px-2 text-right"><Button size="xs" variant="ghost" icon={<HiOutlineTrash />} onClick={() => setLines(lines.filter((_, j) => j !== i))} aria-label="Retirar" /></td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
      <p className={`mt-2 text-sm ${total > 100 ? 'font-semibold text-red-600' : 'text-muted'}`}>
        Rendimento esperado total: {fmtNumber(total)}% · o resto é perda (osso não vendido, sangue, gordura).
      </p>
    </Modal>
  );
}
