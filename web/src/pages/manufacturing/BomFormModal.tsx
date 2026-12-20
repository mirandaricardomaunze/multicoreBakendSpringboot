/** Criar ficha técnica (BOM) — equivalente ao BomFormDialog do desktop. */
import { useEffect, useState } from 'react';
import { HiOutlinePlus, HiOutlineTrash } from 'react-icons/hi2';
import { Button, FormGrid, Input, Modal, Select } from '@/components/ui';
import { useAction } from '@/hooks/api';
import { manufacturingApi } from '@/api/modules/manufacturing';
import type { BomType, CreateBomRequest, ProductDTO } from '@/contracts/generated';

interface Line { productId: string; qty: string; scrap: string }
const num = (s: string) => Number(s.trim().replace(',', '.'));

export function BomFormModal({ open, onClose, products }: { open: boolean; onClose: () => void; products: ProductDTO[] }) {
  const [code, setCode] = useState('');
  const [name, setName] = useState('');
  const [productId, setProductId] = useState('');
  const [baseQty, setBaseQty] = useState('1');
  const [bomType, setBomType] = useState<BomType>('STANDARD');
  const [labor, setLabor] = useState('0');
  const [overhead, setOverhead] = useState('0');
  const [lines, setLines] = useState<Line[]>([]);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    if (!open) return;
    setCode(''); setName(''); setProductId(''); setBaseQty('1'); setBomType('STANDARD'); setLabor('0'); setOverhead('0');
    setLines([{ productId: '', qty: '1', scrap: '0' }]); setError(null);
  }, [open]);

  const save = useAction((req: CreateBomRequest) => manufacturingApi.createBom(req), {
    success: () => `Ficha técnica ${code.trim()} «${name.trim()}» registada.`,
    invalidate: [['manufacturing']],
    onSuccess: onClose,
  });

  const submit = () => {
    setError(null);
    if (!code.trim()) return setError('O código da ficha é obrigatório.');
    if (!name.trim()) return setError('O nome da ficha é obrigatório.');
    if (!productId) return setError('Seleccione o produto final.');
    const base = num(baseQty);
    if (!(base > 0)) return setError('A quantidade base deve ser positiva.');
    const l = num(labor || '0'), o = num(overhead || '0');
    if (Number.isNaN(l) || Number.isNaN(o)) return setError('Custos estimados inválidos.');
    const items = lines.filter((x) => x.productId).map((x) => ({
      rawMaterialProductId: Number(x.productId), requiredQuantity: num(x.qty), scrapPercentage: num(x.scrap || '0'),
    }));
    if (items.length === 0) return setError('Indique pelo menos uma matéria-prima.');
    if (items.some((i) => !(i.requiredQuantity! > 0) || Number.isNaN(i.scrapPercentage))) return setError('As quantidades das matérias-primas devem ser positivas.');
    save.mutate({
      bomCode: code.trim(), name: name.trim(), finishedProductId: Number(productId), baseQuantity: base, bomType,
      estimatedLaborCost: l, estimatedOverheadCost: o, items,
    });
  };

  const productOptions = products.map((p) => ({ value: p.id!, label: `${p.sku ?? ''} - ${p.name ?? ''}` }));
  const setLine = (i: number, patch: Partial<Line>) => setLines(lines.map((x, j) => (j === i ? { ...x, ...patch } : x)));

  return (
    <Modal open={open} onClose={onClose} title="Criar nova ficha técnica (BOM)" size="lg"
      footer={<><Button variant="outline" onClick={onClose}>Cancelar</Button><Button loading={save.isPending} onClick={submit}>Guardar</Button></>}>
      <div className="space-y-4">
        <p className="text-sm text-muted">Definição da fórmula e matérias-primas para fabrico.</p>
        <FormGrid>
          <Input label="Código da ficha" required value={code} onChange={(e) => setCode(e.target.value)} />
          <Input label="Nome da ficha" required value={name} onChange={(e) => setName(e.target.value)} />
          <Select label="Produto acabado" required placeholder="Seleccione…" value={productId} onChange={(e) => setProductId(e.target.value)} options={productOptions} />
          <Input label="Quantidade base" required inputMode="decimal" value={baseQty} onChange={(e) => setBaseQty(e.target.value)} />
          <Select label="Tipo" value={bomType} onChange={(e) => setBomType(e.target.value as BomType)}
            options={[{ value: 'STANDARD', label: 'Padrão' }, { value: 'DISASSEMBLY', label: 'Desmontagem' }, { value: 'KIT', label: 'Kit' }]} />
          <div />
          <Input label="Mão de obra est. (MT)" inputMode="decimal" value={labor} onChange={(e) => setLabor(e.target.value)} />
          <Input label="Custos gerais est. (MT)" inputMode="decimal" value={overhead} onChange={(e) => setOverhead(e.target.value)} />
        </FormGrid>

        <div>
          <div className="mb-2 flex flex-wrap items-center justify-between gap-x-3 gap-y-2">
            <h4 className="text-sm font-semibold">Matérias-primas</h4>
            <Button size="xs" variant="outline" icon={<HiOutlinePlus />} onClick={() => setLines([...lines, { productId: '', qty: '1', scrap: '0' }])}>Adicionar</Button>
          </div>
          <div className="space-y-2">
            {lines.map((l, i) => (
              <div key={i} className="form-flow">
                <Select label={i === 0 ? 'Produto' : undefined} placeholder="Seleccione…" value={l.productId} onChange={(e) => setLine(i, { productId: e.target.value })}
                  options={productOptions.filter((p) => String(p.value) !== productId)} />
                <Input label={i === 0 ? 'Quantidade' : undefined} inputMode="decimal" value={l.qty} onChange={(e) => setLine(i, { qty: e.target.value })} />
                <Input label={i === 0 ? 'Desperdício %' : undefined} inputMode="decimal" value={l.scrap} onChange={(e) => setLine(i, { scrap: e.target.value })} />
                <Button variant="ghost" icon={<HiOutlineTrash />} aria-label="Remover" disabled={lines.length === 1} onClick={() => setLines(lines.filter((_, j) => j !== i))} />
              </div>
            ))}
          </div>
        </div>
        {error && <p className="text-sm text-red-600">{error}</p>}
      </div>
    </Modal>
  );
}
