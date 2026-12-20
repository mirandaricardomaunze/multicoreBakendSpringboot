/** Centros de custo — accounting/CostCentersPanel + CostCenterFormDialog do desktop (no desktop vivem em Configurações). */
import { useState } from 'react';
import { HiArrowPath, HiOutlinePencil, HiOutlinePlus, HiOutlineStar, HiOutlineTrash } from 'react-icons/hi2';
import toast from 'react-hot-toast';
import { Badge, Button, ConfirmDialog, DataTable, Input, Modal, Select, type Column, ActionMenu } from '@/components/ui';
import { useAction, useApi } from '@/hooks/api';
import { accountingApi } from '@/api/modules/accounting';
import type { CostCenterDTO, SaveCostCenterRequest } from '@/contracts/generated';
import { useIsManager } from './shared';

export function CostCentersTab() {
  const manager = useIsManager();
  const q = useApi(['accounting', 'cost-centers'], accountingApi.listCostCenters);
  const [selectedId, setSelectedId] = useState<number | null>(null);
  const [form, setForm] = useState<'new' | CostCenterDTO | null>(null);
  const [deleting, setDeleting] = useState(false);
  const sel = (q.data ?? []).find((c) => c.id === selectedId) ?? null;
  const manual = sel?.type === 'MANUAL';
  const makeDefault = useAction((c: CostCenterDTO) => accountingApi.setDefaultCostCenter(c.id!), {
    success: (d) => `Centro por omissão: ${d.code} — ${d.name}.`, invalidate: [['accounting', 'cost-centers']],
  });
  const del = useAction((c: CostCenterDTO) => accountingApi.deleteCostCenter(c.id!), {
    success: `Centro ${sel?.code ?? ''} apagado.`, invalidate: [['accounting', 'cost-centers']],
    onSuccess: () => { setDeleting(false); setSelectedId(null); },
  });
  const def = (q.data ?? []).find((c) => c.defaultCenter);
  const need = (fn: (c: CostCenterDTO) => void) => () => (sel ? fn(sel) : toast('Seleccione o centro de custo.'));

  const columns: Column<CostCenterDTO>[] = [
    { key: 'code', header: 'Código' },
    { key: 'name', header: 'Nome' },
    { key: 'type', header: 'Tipo', value: (c) => (c.type === 'WAREHOUSE' ? 'Armazém' : 'Manual') },
    { key: 'active', header: 'Estado', value: (c) => (c.active ? 'Activo' : 'Inactivo'),
      render: (c) => <Badge tone={c.active ? 'green' : 'slate'}>{c.active ? 'Activo' : 'Inactivo'}</Badge> },
    { key: 'defaultCenter', header: 'Por omissão', render: (c) => (c.defaultCenter ? <Badge tone="blue">Sim</Badge> : '') },
  ];
  return (
    <>
      <p className="mb-2 text-sm text-muted">
        {def ? `Centro por omissão: ${def.code} — ${def.name} (lançamentos sem armazém nem centro escolhido).` : 'Centro por omissão: nenhum definido.'}
      </p>
      <DataTable columns={columns} rows={q.data} loading={q.isLoading} onRowClick={(c) => setSelectedId(c.id ?? null)} selectedKey={sel?.id ?? null}
        toolbar={<>
          <Button size="sm" variant="outline" icon={<HiArrowPath />} onClick={() => q.refetch()}>Actualizar</Button>
          <Button size="sm" variant="success" icon={<HiOutlinePlus />} disabled={!manager} onClick={() => setForm('new')}>Novo centro</Button>
          <ActionMenu label="Acções">
            <Button size="sm" variant="outline" icon={<HiOutlinePencil />} disabled={!manager || (!!sel && !manual)} onClick={need((c) => setForm(c))}>Editar</Button>
            <Button size="sm" variant="outline" icon={<HiOutlineStar />} disabled={!manager || (!!sel && (!sel.active || sel.defaultCenter))}
              loading={makeDefault.isPending} onClick={need((c) => makeDefault.mutate(c))}
              title="Centro usado quando o lançamento não tem armazém nem centro escolhido">Tornar por omissão</Button>
            <Button size="sm" variant="danger" icon={<HiOutlineTrash />} disabled={!manager || (!!sel && (!manual || sel.defaultCenter))}
              onClick={need(() => setDeleting(true))}>Apagar</Button>
          </ActionMenu>
        </>} />
      <p className="mt-2 text-xs text-muted">
        Os centros de armazém são criados com o armazém e acompanham o seu nome e estado. Um centro com lançamentos não se apaga: desactive-o.
      </p>
      {form && <CostCenterDialog existing={form === 'new' ? null : form} onClose={() => setForm(null)} />}
      <ConfirmDialog open={deleting} onClose={() => setDeleting(false)} loading={del.isPending} title="Apagar centro de custo" confirmLabel="Apagar"
        message={`Apagar o centro ${sel?.code ?? ''} — ${sel?.name ?? ''}? Só é possível se o centro não tiver lançamentos.`}
        onConfirm={() => sel && del.mutate(sel)} />
    </>
  );
}

function CostCenterDialog({ existing, onClose }: { existing: CostCenterDTO | null; onClose: () => void }) {
  const [code, setCode] = useState(existing?.code ?? '');
  const [name, setName] = useState(existing?.name ?? '');
  const [active, setActive] = useState(existing ? existing.active : true);
  const save = useAction(
    (req: SaveCostCenterRequest) => (existing ? accountingApi.updateCostCenter(existing.id!, req) : accountingApi.createCostCenter(req)),
    { success: 'Centro de custo guardado.', invalidate: [['accounting', 'cost-centers']], onSuccess: onClose },
  );
  return (
    <Modal open onClose={onClose} title={existing ? 'Editar centro de custo' : 'Novo centro de custo'} size="sm"
      footer={<><Button variant="outline" onClick={onClose}>Cancelar</Button>
        <Button loading={save.isPending} onClick={() => save.mutate({ code: code.trim(), name: name.trim(), active: existing ? active : null })}>Guardar</Button></>}>
      <div className="form-flow">
        <Input label="Código" required hint="Único na empresa, até 20 caracteres." maxLength={20} value={code} onChange={(e) => setCode(e.target.value)} />
        <Input label="Nome" required hint="Ex.: Administração, Frota, Produção." value={name} onChange={(e) => setName(e.target.value)} />
        <Select label="Estado" disabled={!existing} value={active ? 'A' : 'I'} onChange={(e) => setActive(e.target.value === 'A')}
          options={[{ value: 'A', label: 'Activo' }, { value: 'I', label: 'Inactivo' }]} />
      </div>
    </Modal>
  );
}
