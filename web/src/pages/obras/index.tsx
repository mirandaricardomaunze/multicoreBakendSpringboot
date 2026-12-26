/**
 * Obras — equivalente web de gui/sector/ProjectsPanel.java (módulo "obras" de SectorModules).
 * Obras à esquerda; à direita o extracto da obra seleccionada (encomendas, faturas e dívida).
 * As encomendas ligam-se à obra no editor de encomendas (Comercial).
 */
import { useMemo, useState } from 'react';
import { HiOutlineHomeModern, HiOutlinePencil, HiOutlinePlus, HiOutlineClipboardDocumentList, HiOutlineBanknotes, HiArrowPath } from 'react-icons/hi2';
import {
  Badge, Button, Card, Checkbox, DataTable, EmptyState, Input, KpiCard, KpiGrid, Loading, ErrorState, Modal, PageHeader, Select,
  StatusBadge, type Column, useRevealDetail,
} from '@/components/ui';
import { useAction, useApi } from '@/hooks/api';
import { useCanChangeRecords } from '@/hooks/useAccess';
import { sectorProjectsApi } from '@/api/modules/sectorProjects';
import { companyId } from '@/api/modules/sectorLookups';
import { EntitySelect, sum, useClients } from '@/components/sector/shared';
import { fmtDate, fmtMoney } from '@/lib/format';
import type { CustomerProjectDTO, ProjectStatementLineDTO, SaveCustomerProjectRequest } from '@/contracts/generated';

const KEY = ['sector', 'projects'];

export default function ObrasPage() {
  const list = useApi([...KEY, 'list'], () => sectorProjectsApi.list());
  // A seller only reads projects (SellerWritePolicy): creating and editing stay with management.
  const canChange = useCanChangeRecords();
  const [state, setState] = useState('ACTIVE');
  const [selectedId, setSelectedId] = useState<number | null>(null);
  const detailGrid = useRevealDetail(selectedId);
  const [form, setForm] = useState<{ existing: CustomerProjectDTO | null } | null>(null);

  const all = useMemo(() => list.data ?? [], [list.data]);
  const rows = useMemo(() => all.filter((p) => (state === 'ACTIVE' ? p.active : state === 'INACTIVE' ? !p.active : true)), [all, state]);
  const selected = all.find((p) => p.id === selectedId) ?? null;

  const columns: Column<CustomerProjectDTO>[] = [
    { key: 'code', header: 'Código' },
    { key: 'name', header: 'Obra' },
    { key: 'clientName', header: 'Cliente' },
    { key: 'orderCount', header: 'Encomendas', align: 'right' },
    { key: 'orderedTotal', header: 'Encomendado', align: 'right', render: (p) => fmtMoney(p.orderedTotal) },
    { key: 'outstanding', header: 'Em dívida', align: 'right', render: (p) => fmtMoney(p.outstanding) },
    { key: 'active', header: 'Estado', render: (p) => <Badge tone={p.active ? 'green' : 'slate'}>{p.active ? 'Activa' : 'Inactiva'}</Badge> },
  ];

  return (
    <>
      <PageHeader title="Obras" icon={<HiOutlineHomeModern />}
        subtitle="Obras e projectos dos clientes: encomendas, faturas e dívida de cada obra num só extracto."
        actions={<>
          <Button variant="outline" icon={<HiArrowPath />} onClick={() => list.refetch()}>Actualizar</Button>
          {canChange && <Button variant="outline" icon={<HiOutlinePencil />} disabled={!selected} onClick={() => selected && setForm({ existing: selected })}>Editar</Button>}
          {canChange && <Button variant="success" icon={<HiOutlinePlus />} onClick={() => setForm({ existing: null })}>Nova Obra</Button>}
        </>} />
      <KpiGrid>
        <KpiCard label="Obras activas" value={all.filter((p) => p.active).length} hint="Aceitam encomendas" icon={<HiOutlineHomeModern />} tone="blue" />
        <KpiCard label="Encomendado" value={fmtMoney(sum(all, (p) => p.orderedTotal))} hint="Em todas as obras" icon={<HiOutlineClipboardDocumentList />} tone="slate" />
        <KpiCard label="Em dívida" value={fmtMoney(sum(all, (p) => p.outstanding))} hint="Faturado e não pago" icon={<HiOutlineBanknotes />} tone="red" />
      </KpiGrid>
      {list.error && <ErrorState error={list.error} onRetry={() => list.refetch()} />}

      <div ref={detailGrid} className="grid grid-cols-1 gap-4 xl:grid-cols-2">
        <DataTable columns={columns} rows={rows} loading={list.isLoading} searchPlaceholder="Obra, código ou cliente…"
          onRowClick={(p) => setSelectedId(p.id ?? null)} selectedKey={selectedId}
          toolbar={<Select value={state} onChange={(e) => setState(e.target.value)} className="w-40"
            options={[{ value: '', label: 'Todos os estados' }, { value: 'ACTIVE', label: 'Activa' }, { value: 'INACTIVE', label: 'Inactiva' }]} />} />
        {selected ? <Statement project={selected} /> : (
          <Card>
            <EmptyState title="Extracto por obra"
              description="Escolha uma obra para ver as encomendas, as faturas e o que o cliente ainda deve nessa obra. As encomendas ligam-se à obra no editor de encomendas." />
          </Card>
        )}
      </div>

      {form && <ProjectFormModal existing={form.existing} onClose={() => setForm(null)} onSaved={(p) => { setForm(null); setSelectedId(p.id ?? null); }} />}
    </>
  );
}

function Statement({ project }: { project: CustomerProjectDTO }) {
  const q = useApi([...KEY, 'statement', project.id], () => sectorProjectsApi.statement(project.id!));
  const columns: Column<ProjectStatementLineDTO>[] = [
    { key: 'orderNumber', header: 'Encomenda' },
    { key: 'orderDate', header: 'Data', render: (l) => fmtDate(l.orderDate) },
    { key: 'orderStatus', header: 'Estado', render: (l) => <StatusBadge status={l.orderStatus} /> },
    { key: 'orderTotal', header: 'Total', align: 'right', render: (l) => fmtMoney(l.orderTotal) },
    { key: 'invoiceNumber', header: 'Fatura', render: (l) => l.invoiceNumber ?? 'Por faturar' },
    { key: 'invoiceTotal', header: 'Faturado', align: 'right', render: (l) => fmtMoney(l.invoiceTotal ?? 0) },
    { key: 'outstanding', header: 'Em dívida', align: 'right', render: (l) => fmtMoney(l.outstanding ?? 0) },
  ];
  const s = q.data;
  const p = s?.project ?? project;
  const meta = [p.clientName, p.address, p.contact].filter(Boolean).join('  ·  ');
  return (
    <Card title={`${p.name ?? ''}  ·  ${p.code ?? ''}`}>
      <p className="mb-3 text-sm text-muted">{meta}</p>
      {q.isLoading ? <Loading /> : q.error ? <ErrorState error={q.error} onRetry={() => q.refetch()} /> : (
        <>
          <DataTable columns={columns} rows={s?.lines ?? []} search={false} dense rowKey={(l, i) => `${l.orderId ?? 'x'}-${i}`} />
          <div className={`mt-3 text-sm font-semibold ${Number(s?.outstanding ?? 0) > 0 ? 'text-red-600' : 'text-emerald-600'}`}>
            Encomendado {fmtMoney(s?.orderedTotal)}   ·   Faturado {fmtMoney(s?.invoicedTotal)}   ·   Em dívida {fmtMoney(s?.outstanding)}
          </div>
        </>
      )}
    </Card>
  );
}

function ProjectFormModal({ existing, onClose, onSaved }: { existing: CustomerProjectDTO | null; onClose: () => void; onSaved: (p: CustomerProjectDTO) => void }) {
  const clients = useClients();
  const [clientId, setClientId] = useState<number | null>(existing?.clientId ?? null);
  const [name, setName] = useState(existing?.name ?? '');
  const [address, setAddress] = useState(existing?.address ?? '');
  const [contact, setContact] = useState(existing?.contact ?? '');
  const [active, setActive] = useState(existing ? existing.active : true);
  const [error, setError] = useState<string | null>(null);

  const save = useAction((req: SaveCustomerProjectRequest) => sectorProjectsApi.save(req), {
    success: (p) => (existing ? 'Obra actualizada.' : `Obra ${p.code ?? ''} criada.`),
    invalidate: [KEY],
    onSuccess: onSaved,
  });
  const submit = () => {
    if (!clientId) return setError('Escolha o cliente.');
    if (!name.trim()) return setError('Indique o nome da obra.');
    setError(null);
    save.mutate({
      id: existing?.id ?? null, companyId: companyId(), clientId, name: name.trim(), address: address.trim(), contact: contact.trim(), active,
    });
  };
  const clientOptions = (clients.data ?? []).filter((c) => c.taxId !== '000000000');

  return (
    <Modal open onClose={onClose} title={existing ? 'Editar Obra' : 'Nova Obra'} size="sm"
      footer={<><Button variant="outline" onClick={onClose}>Cancelar</Button><Button loading={save.isPending} onClick={submit}>Guardar</Button></>}>
      <div className="form-flow">
        <p className="text-xs text-muted">Extracto, entregas e crédito por obra</p>
        <EntitySelect label="Cliente" required placeholder={clients.isLoading ? 'A carregar…' : 'Escolha o cliente'} items={clientOptions}
          getId={(c) => c.id} getLabel={(c) => `${c.name ?? ''}${c.taxId ? `  ·  NUIT ${c.taxId}` : ''}`} value={clientId} onChange={setClientId} />
        <Input label="Nome da obra" required hint="Ex.: Moradia Triunfo, Armazém da Matola" value={name} onChange={(e) => setName(e.target.value)} />
        <Input label="Morada da obra" value={address} onChange={(e) => setAddress(e.target.value)} />
        <Input label="Contacto no local" value={contact} onChange={(e) => setContact(e.target.value)} />
        <Checkbox label="Obra activa (aceita encomendas)" checked={active} onChange={setActive} />
        {error && <p className="text-sm text-red-600">{error}</p>}
      </div>
    </Modal>
  );
}
