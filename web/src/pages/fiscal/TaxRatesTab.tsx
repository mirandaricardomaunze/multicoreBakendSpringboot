/** Taxas Fiscais — FiscalTaxRatesTab do desktop. */
import { useState } from 'react';
import { HiArrowPath, HiOutlinePencil, HiOutlinePlus, HiOutlinePower } from 'react-icons/hi2';
import toast from 'react-hot-toast';
import { Badge, Button, DataTable, Input, Modal, Select, type Column, ActionMenu } from '@/components/ui';
import { useAction, useApi } from '@/hooks/api';
import { fiscalApi } from '@/api/modules/fiscal';
import type { CreateTaxRateRequest, TaxRateDTO } from '@/contracts/generated';
import { humanize } from '@/lib/format';
import { parseNumber, pctLabel } from './shared';

const TAX_TYPES = ['IVA_STANDARD', 'IVA_REDUCED', 'IVA_ZERO', 'IVA_EXEMPT', 'WITHHOLDING', 'CORPORATE_INCOME', 'EXCISE'];

export function TaxRatesTab() {
  const q = useApi(['fiscal', 'tax-rates'], fiscalApi.getAllTaxRates);
  const [state, setState] = useState('');
  const [selected, setSelected] = useState<TaxRateDTO | null>(null);
  const [form, setForm] = useState<'new' | TaxRateDTO | null>(null);
  const toggle = useAction((t: TaxRateDTO) => (t.active ? fiscalApi.deactivateTaxRate(t.id!) : fiscalApi.activateTaxRate(t.id!)), {
    success: 'Taxa fiscal actualizada.', invalidate: [['fiscal', 'tax-rates']], onSuccess: () => setSelected(null),
  });
  const rows = (q.data ?? []).filter((t) => !state || (state === 'A' ? t.active : !t.active));
  const need = (fn: (t: TaxRateDTO) => void) => () => (selected ? fn(selected) : toast('Seleccione uma taxa.'));

  const columns: Column<TaxRateDTO>[] = [
    { key: 'code', header: 'Código' },
    { key: 'name', header: 'Designação' },
    { key: 'type', header: 'Tipo', value: (t) => humanize(t.type) },
    { key: 'rate', header: 'Taxa (%)', align: 'right', render: (t) => pctLabel(t.rate) },
    { key: 'legalBasis', header: 'Base Legal' },
    { key: 'active', header: 'Estado', value: (t) => (t.active ? 'Activa' : 'Inactiva'), render: (t) => <Badge tone={t.active ? 'green' : 'slate'}>{t.active ? 'Activa' : 'Inactiva'}</Badge> },
  ];
  return (
    <>
      <DataTable columns={columns} rows={rows} loading={q.isLoading} onRowClick={setSelected} selectedKey={selected?.id ?? null}
        searchPlaceholder="Código, designação, tipo ou base legal…"
        toolbar={<>
          <Select value={state} onChange={(e) => setState(e.target.value)} className="w-40"
            options={[{ value: '', label: 'Todos os estados' }, { value: 'A', label: 'Activa' }, { value: 'I', label: 'Inactiva' }]} />
          <Button size="sm" variant="outline" icon={<HiArrowPath />} onClick={() => q.refetch()}>Actualizar</Button>
          <ActionMenu label="Acções">
            <Button size="sm" variant="outline" icon={<HiOutlinePower />} loading={toggle.isPending} onClick={need((t) => toggle.mutate(t))}>Activar / Desactivar</Button>
            <Button size="sm" icon={<HiOutlinePencil />} onClick={need((t) => setForm(t))}>Editar</Button>
          </ActionMenu>
          <Button size="sm" variant="success" icon={<HiOutlinePlus />} onClick={() => setForm('new')}>Nova Taxa</Button>
        </>} />
      {form && <TaxRateDialog existing={form === 'new' ? null : form} onClose={() => setForm(null)} />}
    </>
  );
}

function TaxRateDialog({ existing, onClose }: { existing: TaxRateDTO | null; onClose: () => void }) {
  const [f, setF] = useState({
    code: existing?.code ?? '', name: existing?.name ?? '', type: existing?.type ?? 'IVA_STANDARD',
    rate: existing?.rate != null ? String(existing.rate) : '0.16', legal: existing?.legalBasis ?? '',
  });
  const save = useAction((req: CreateTaxRateRequest) => (existing ? fiscalApi.updateTaxRate(existing.id!, req) : fiscalApi.createTaxRate(req)), {
    success: 'Taxa fiscal guardada.', invalidate: [['fiscal', 'tax-rates']], onSuccess: onClose,
  });
  const submit = () => {
    if (!f.code.trim() || !f.name.trim()) return toast.error('Corrija os campos assinalados.');
    const rate = parseNumber(f.rate);
    if (rate == null || rate < 0) return toast.error('Indique a taxa em fracção (ex.: 0.16 para 16%).');
    save.mutate({ code: f.code.trim(), name: f.name.trim(), type: f.type, rate, legalBasis: f.legal.trim() || null });
  };
  return (
    <Modal open onClose={onClose} title={existing ? 'Editar Taxa Fiscal' : 'Nova Taxa Fiscal'} size="sm"
      footer={<><Button variant="outline" onClick={onClose}>Cancelar</Button><Button loading={save.isPending} onClick={submit}>Guardar</Button></>}>
      <div className="form-flow">
        <Input label="Código" required readOnly={!!existing} value={f.code} onChange={(e) => setF({ ...f, code: e.target.value })} />
        <Input label="Designação" required value={f.name} onChange={(e) => setF({ ...f, name: e.target.value })} />
        <Select label="Tipo" value={f.type} onChange={(e) => setF({ ...f, type: e.target.value })} options={TAX_TYPES.map((t) => ({ value: t, label: humanize(t) }))} />
        <Input label="Taxa (fracção, ex: 0.16 para 16%)" inputMode="decimal" value={f.rate} onChange={(e) => setF({ ...f, rate: e.target.value })} />
        <Input label="Base Legal" value={f.legal} onChange={(e) => setF({ ...f, legal: e.target.value })} />
      </div>
    </Modal>
  );
}
