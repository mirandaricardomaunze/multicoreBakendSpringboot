/** Retenções na Fonte — FiscalWithholdingsTab do desktop. */
import { useState } from 'react';
import { HiArrowPath, HiOutlineCheck, HiOutlinePlus, HiOutlineTrash } from 'react-icons/hi2';
import toast from 'react-hot-toast';
import { Button, ConfirmDialog, DataTable, FormGrid, Input, Modal, Select, StatusBadge, type Column, ActionMenu } from '@/components/ui';
import { useAction, useApi } from '@/hooks/api';
import { fiscalApi } from '@/api/modules/fiscal';
import type { CreateWithholdingRequest, WithholdingRecordDTO } from '@/contracts/generated';
import { fmtDate, fmtMoney, today } from '@/lib/format';
import { parseNumber, pctLabel, useCompanyId } from './shared';

const CATEGORIES: Record<string, string> = { SERVICES: 'Serviços', RENT: 'Rendas', NON_RESIDENT: 'Não residentes', OTHER: 'Outros' };

export function WithholdingsTab() {
  const companyId = useCompanyId();
  const q = useApi(['fiscal', 'withholdings', companyId], () => fiscalApi.getWithholdings(companyId!), { enabled: companyId != null });
  const [state, setState] = useState('');
  const [selected, setSelected] = useState<WithholdingRecordDTO | null>(null);
  const [creating, setCreating] = useState(false);
  const [deleting, setDeleting] = useState(false);
  const deliver = useAction((w: WithholdingRecordDTO) => fiscalApi.deliverWithholding(w.id!), {
    success: 'Retenção marcada como entregue.', invalidate: [['fiscal', 'withholdings']],
  });
  const del = useAction((w: WithholdingRecordDTO) => fiscalApi.deleteWithholding(w.id!), {
    success: 'Retenção eliminada.', invalidate: [['fiscal', 'withholdings']], onSuccess: () => { setDeleting(false); setSelected(null); },
  });
  const rows = (q.data ?? []).filter((w) => !state || w.status === state);
  const need = (fn: (w: WithholdingRecordDTO) => void) => () => (selected ? fn(selected) : toast('Seleccione um registo.'));

  const columns: Column<WithholdingRecordDTO>[] = [
    { key: 'recordDate', header: 'Data', render: (w) => fmtDate(w.recordDate) },
    { key: 'beneficiaryName', header: 'Beneficiário' },
    { key: 'beneficiaryTaxId', header: 'NUIT', wideOnly: true },
    { key: 'serviceDescription', header: 'Descrição', wideOnly: true },
    { key: 'taxCategory', header: 'Categoria', value: (w) => CATEGORIES[w.taxCategory ?? ''] ?? w.taxCategory },
    { key: 'baseAmount', header: 'Base (MT)', align: 'right', render: (w) => fmtMoney(w.baseAmount) },
    { key: 'taxRate', header: 'Taxa', wideOnly: true, align: 'right', render: (w) => pctLabel(w.taxRate) },
    { key: 'withheldAmount', header: 'Retido (MT)', align: 'right', render: (w) => fmtMoney(w.withheldAmount) },
    { key: 'netPaid', header: 'Líquido (MT)', align: 'right', render: (w) => fmtMoney(w.netPaid) },
    { key: 'status', header: 'Estado', render: (w) => <StatusBadge status={w.status} /> },
    { key: 'deliveredAt', header: 'Entregue em', render: (w) => fmtDate(w.deliveredAt) },
  ];
  return (
    <>
      <DataTable columns={columns} rows={rows} loading={q.isLoading} onRowClick={setSelected} selectedKey={selected?.id ?? null}
        searchPlaceholder="Beneficiário, NUIT, descrição ou categoria…"
        toolbar={<>
          <Select value={state} onChange={(e) => setState(e.target.value)} className="w-40"
            options={[{ value: '', label: 'Todos os estados' }, { value: 'PENDING', label: 'Pendente' }, { value: 'DELIVERED', label: 'Entregue' }, { value: 'CANCELLED', label: 'Cancelado' }]} />
          <Button size="sm" variant="outline" icon={<HiArrowPath />} onClick={() => q.refetch()}>Actualizar</Button>
          <ActionMenu label="Acções">
            <Button size="sm" variant="danger" icon={<HiOutlineTrash />} onClick={need(() => setDeleting(true))}>Eliminar</Button>
            <Button size="sm" variant="success" icon={<HiOutlineCheck />} loading={deliver.isPending} onClick={need((w) => deliver.mutate(w))}>Marcar como Entregue</Button>
          </ActionMenu>
          <Button size="sm" variant="success" icon={<HiOutlinePlus />} onClick={() => setCreating(true)}>Registar Retenção</Button>
        </>} />
      {creating && companyId != null && <WithholdingDialog companyId={companyId} onClose={() => setCreating(false)} />}
      <ConfirmDialog open={deleting} onClose={() => setDeleting(false)} loading={del.isPending} title="Eliminar Retenção na Fonte" confirmLabel="Eliminar"
        message={`Tem a certeza que deseja eliminar o registo de retenção de ${selected?.beneficiaryName ?? ''}?`}
        onConfirm={() => selected && del.mutate(selected)} />
    </>
  );
}

function WithholdingDialog({ companyId, onClose }: { companyId: number; onClose: () => void }) {
  const [f, setF] = useState({ date: today(), name: '', taxId: '', desc: '', cat: 'SERVICES', base: '0', rate: '0.10' });
  const save = useAction((req: CreateWithholdingRequest) => fiscalApi.createWithholding(req), {
    success: 'Retenção na fonte registada.', invalidate: [['fiscal', 'withholdings']], onSuccess: onClose,
  });
  const submit = () => {
    if (!f.name.trim() || !f.desc.trim()) return toast.error('Corrija os campos assinalados.');
    const base = parseNumber(f.base), rate = parseNumber(f.rate);
    if (base == null || rate == null) return toast.error('Indique a base e a taxa em valores numéricos.');
    save.mutate({
      companyId, recordDate: f.date, beneficiaryName: f.name.trim(), beneficiaryTaxId: f.taxId.trim() || null,
      serviceDescription: f.desc.trim(), baseAmount: base, taxRate: rate, taxCategory: f.cat,
    });
  };
  return (
    <Modal open onClose={onClose} title="Registar Retenção na Fonte" size="md"
      footer={<><Button variant="outline" onClick={onClose}>Cancelar</Button><Button loading={save.isPending} onClick={submit}>Guardar</Button></>}>
      <FormGrid>
        <Input label="Data" type="date" value={f.date} onChange={(e) => setF({ ...f, date: e.target.value })} />
        <Input label="Beneficiário" required value={f.name} onChange={(e) => setF({ ...f, name: e.target.value })} />
        <Input label="NUIT do Beneficiário" value={f.taxId} onChange={(e) => setF({ ...f, taxId: e.target.value })} />
        <Input label="Descrição do Serviço" required value={f.desc} onChange={(e) => setF({ ...f, desc: e.target.value })} />
        <Select label="Categoria" value={f.cat} onChange={(e) => setF({ ...f, cat: e.target.value })}
          options={Object.entries(CATEGORIES).map(([value, label]) => ({ value, label }))} />
        <Input label="Base (MT)" inputMode="decimal" value={f.base} onChange={(e) => setF({ ...f, base: e.target.value })} />
        <Input label="Taxa (fracção, ex: 0.10)" inputMode="decimal" value={f.rate} onChange={(e) => setF({ ...f, rate: e.target.value })} />
      </FormGrid>
    </Modal>
  );
}
