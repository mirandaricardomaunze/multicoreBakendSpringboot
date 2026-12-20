/** Lançar ordem de produção — equivalente a ProductionOrderOperationsCoordinator.openNewOrderDialog. */
import { useEffect, useState } from 'react';
import { Button, EmptyState, FormGrid, Input, Modal, Select } from '@/components/ui';
import { useAction } from '@/hooks/api';
import { manufacturingApi } from '@/api/modules/manufacturing';
import { fmtNumber, today } from '@/lib/format';
import type { BillOfMaterialsDTO, CreateProductionOrderRequest, WarehouseDTO } from '@/contracts/generated';

function plusDays(days: number) {
  const d = new Date(`${today()}T00:00:00`);
  d.setDate(d.getDate() + days);
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`;
}

export function OrderFormModal({ open, onClose, boms, warehouses }: { open: boolean; onClose: () => void; boms: BillOfMaterialsDTO[]; warehouses: WarehouseDTO[] }) {
  const [bomId, setBomId] = useState('');
  const [qty, setQty] = useState('1');
  const [src, setSrc] = useState('');
  const [tgt, setTgt] = useState('');
  const [endDate, setEndDate] = useState('');
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    if (!open) return;
    setBomId(boms[0]?.id ? String(boms[0].id) : '');
    setQty('1');
    setSrc(warehouses[0]?.id ? String(warehouses[0].id) : '');
    setTgt(warehouses[0]?.id ? String(warehouses[0].id) : '');
    setEndDate(plusDays(7));
    setError(null);
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [open]);

  const bom = boms.find((b) => String(b.id) === bomId);
  const save = useAction((req: CreateProductionOrderRequest) => manufacturingApi.createOrder(req), {
    success: (r) => `Ordem de produção de ${fmtNumber(r?.plannedQuantity)} de «${r?.finishedProductName ?? bom?.finishedProductName ?? ''}» criada.`,
    invalidate: [['manufacturing']],
    onSuccess: onClose,
  });

  const submit = () => {
    setError(null);
    if (!bomId) return setError('Seleccione a ficha técnica.');
    const q = Number(qty.trim().replace(',', '.'));
    if (!(q > 0)) return setError('A quantidade a produzir deve ser maior que zero.');
    if (!src || !tgt) return setError('Seleccione os armazéns de origem e destino.');
    save.mutate({ bomId: Number(bomId), plannedQuantity: q, sourceWarehouseId: Number(src), targetWarehouseId: Number(tgt), plannedEndDate: endDate || null });
  };

  const whOptions = warehouses.map((w) => ({ value: w.id!, label: `${w.name ?? ''}${w.warehouseNumber ? ` (${w.warehouseNumber})` : ''}` }));

  return (
    <Modal open={open} onClose={onClose} title="Lançar nova ordem de produção"
      footer={boms.length ? <><Button variant="outline" onClick={onClose}>Cancelar</Button><Button loading={save.isPending} onClick={submit}>Lançar</Button></> : undefined}>
      {boms.length === 0 ? (
        <EmptyState title="Sem fichas técnicas" description="Crie primeiro pelo menos uma Ficha Técnica (BOM) antes de lançar ordens de produção." />
      ) : (
        <div className="space-y-3">
          <p className="text-sm text-muted">Emissão de ordem de fabrico com apuramento de componentes.</p>
          <FormGrid>
            <Select label="Ficha técnica (BOM)" required value={bomId} onChange={(e) => setBomId(e.target.value)} containerClassName="field-full"
              options={boms.map((b) => ({ value: b.id!, label: `${b.bomCode ?? ''} - ${b.finishedProductName ?? ''} (${b.name ?? ''})` }))} />
            <Input label="Quantidade a produzir" required inputMode="decimal" value={qty} onChange={(e) => setQty(e.target.value)} />
            <Input label="Data limite prevista" type="date" value={endDate} onChange={(e) => setEndDate(e.target.value)} />
            <Select label="Armazém matéria-prima" required placeholder="Seleccione…" value={src} onChange={(e) => setSrc(e.target.value)} options={whOptions} />
            <Select label="Armazém produto acabado" required placeholder="Seleccione…" value={tgt} onChange={(e) => setTgt(e.target.value)} options={whOptions} />
          </FormGrid>
          {error && <p className="text-sm text-red-600">{error}</p>}
        </div>
      )}
    </Modal>
  );
}
