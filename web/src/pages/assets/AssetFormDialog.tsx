/** Registar Novo Activo Fixo — AssetFormDialog do desktop. */
import { useState } from 'react';
import toast from 'react-hot-toast';
import { Button, FormGrid, Input, Modal, Select } from '@/components/ui';
import { useAction } from '@/hooks/api';
import { assetsApi } from '@/api/modules/assets';
import { AssetCategoryValues, type AssetCategory, type CreateAssetRequest } from '@/contracts/generated';
import { today } from '@/lib/format';
import { CATEGORY, parseNumber } from './shared';

const pct = (c: AssetCategory) => String(Number((CATEGORY[c].rate * 100).toFixed(4)));

export function AssetFormDialog({ onClose }: { onClose: () => void }) {
  const [f, setF] = useState({
    code: '', name: '', category: 'BUILDINGS' as AssetCategory, date: today(), cost: '', residual: '0.00',
    rate: pct('BUILDINGS'), serial: '', location: '', employee: '',
  });
  const set = (patch: Partial<typeof f>) => setF((x) => ({ ...x, ...patch }));
  const save = useAction((req: CreateAssetRequest) => assetsApi.createAsset(req), {
    success: 'Novo activo fixo registado no imobilizado.', invalidate: [['assets']], onSuccess: onClose,
  });

  const submit = () => {
    if (!f.code.trim()) return toast.error('O código do activo é obrigatório.');
    if (!f.name.trim()) return toast.error('A designação do activo é obrigatória.');
    if (!/^\d{4}-\d{2}-\d{2}$/.test(f.date)) return toast.error('A data de aquisição é inválida.');
    const cost = parseNumber(f.cost);
    if (cost == null || cost <= 0) return toast.error('O custo de aquisição deve ser um valor numérico positivo.');
    const residual = f.residual.trim() ? parseNumber(f.residual) : 0;
    if (residual == null) return toast.error('O valor residual deve ser numérico.');
    const rate = parseNumber(f.rate);
    if (rate == null || rate <= 0) return toast.error('A taxa de amortização deve ser maior que zero.');
    if (rate > 100) return toast.error('A taxa de amortização é uma percentagem até 100 %.');
    const opt = (s: string) => (s.trim() ? s.trim() : null);
    save.mutate({
      assetCode: f.code.trim(), name: f.name.trim(), category: f.category, acquisitionDate: f.date,
      // The form shows a percentage (33,33); the server stores the fraction (0,3333) and refuses anything above 1.
      acquisitionCost: cost, residualValue: residual, annualDepreciationRate: Number((rate / 100).toFixed(6)),
      serialNumber: opt(f.serial), location: opt(f.location), assignedEmployee: opt(f.employee),
    });
  };

  return (
    <Modal open onClose={onClose} title="Registar Novo Activo Fixo" size="md"
      footer={<><Button variant="outline" onClick={onClose}>Cancelar</Button><Button loading={save.isPending} onClick={submit}>Guardar</Button></>}>
      <p className="mb-3 text-sm text-muted">Registo de imobilizado e definição das quotas de amortização</p>
      <FormGrid>
        <Input label="Código do Activo" required value={f.code} onChange={(e) => set({ code: e.target.value })} />
        <Input label="Designação / Nome" required value={f.name} onChange={(e) => set({ name: e.target.value })} />
        <Select label="Categoria Contabilística" required value={f.category}
          onChange={(e) => { const c = e.target.value as AssetCategory; set({ category: c, rate: pct(c) }); }}
          options={AssetCategoryValues.map((c) => ({ value: c, label: `${CATEGORY[c].label} (${Math.trunc(CATEGORY[c].rate * 100)}%)` }))} />
        <Input label="Data de Aquisição" required type="date" value={f.date} onChange={(e) => set({ date: e.target.value })} />
        <Input label="Custo de Aquisição (MT)" required inputMode="decimal" value={f.cost} onChange={(e) => set({ cost: e.target.value })} />
        <Input label="Valor Residual (MT)" inputMode="decimal" value={f.residual} onChange={(e) => set({ residual: e.target.value })} />
        <Input label="Taxa Anual IRPC (%)" required inputMode="decimal" value={f.rate} onChange={(e) => set({ rate: e.target.value })} />
        <Input label="Número de Série" value={f.serial} onChange={(e) => set({ serial: e.target.value })} />
        <Input label="Localização Física" value={f.location} onChange={(e) => set({ location: e.target.value })} />
        <Input label="Responsável" value={f.employee} onChange={(e) => set({ employee: e.target.value })} />
      </FormGrid>
    </Modal>
  );
}
