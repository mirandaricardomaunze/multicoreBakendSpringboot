/**
 * Qualidade (EPIs e equipamentos) — equivalente web do QualityPanel do desktop:
 * KPIs, atribuições a colaboradores, radar de validades expiradas e catálogo de equipamentos.
 */
import { useMemo, useState, type ReactNode } from 'react';
import {
  HiOutlineShieldCheck, HiOutlineClipboardDocumentCheck, HiOutlineExclamationCircle, HiOutlineExclamationTriangle, HiOutlineCube,
  HiOutlinePlus, HiOutlineArrowPath,
} from 'react-icons/hi2';
import { Badge, Button, ConfirmDialog, DataTable, EmptyState, KpiCard, KpiGrid, PageHeader, Pager, Select, SearchInput, Tabs, useTab, type Column, type Tone } from '@/components/ui';
import { useAction, useApi } from '@/hooks/api';
import { useSession } from '@/auth/session';
import { qualityApi } from '@/api/modules/quality';
import { fmtDate } from '@/lib/format';
import type { AssignmentStatus, EquipmentDTO, ExpiredEquipmentItemDTO, WorkerEquipmentAssignmentDTO } from '@/contracts/generated';
import { AssignmentModal, CATEGORY_LABELS, EquipmentFormModal, Q, RenewalModal, printDeliverySheet } from './dialogs';

const PAGE_SIZE = 25;
const count = (n: number | undefined, one: string, many: string) => `${n ?? 0} ${(n ?? 0) === 1 ? one : many}`;
const STATUS_FILTER: Array<{ value: AssignmentStatus; label: string }> = [
  { value: 'ACTIVE', label: 'Válidos' }, { value: 'EXPIRING_SOON', label: 'A expirar' }, { value: 'EXPIRED', label: 'Expirados' },
  { value: 'RENEWED', label: 'Renovados' }, { value: 'RETURNED', label: 'Devolvidos' },
];
const tone = (s?: AssignmentStatus | null): Tone => (s === 'EXPIRED' ? 'red' : s === 'EXPIRING_SOON' ? 'amber' : s === 'ACTIVE' ? 'green' : 'slate');
const RowActions = ({ children }: { children: ReactNode }) => <div className="flex justify-end gap-1" onClick={(e) => e.stopPropagation()}>{children}</div>;

export default function QualityPage() {
  const companyId = useSession((s) => s.activeCompanyId) ?? 1;
  const [tab, setTab] = useTab('assignments');
  const kpis = useApi([...Q, 'kpis'], () => qualityApi.getQualityKpis(companyId));
  const [assignOpen, setAssignOpen] = useState(false);
  const [renewId, setRenewId] = useState<number | null>(null);
  const k = kpis.data;
  return (
    <>
      <PageHeader title="Qualidade e EPIs" subtitle="Equipamentos de protecção, ferramentas e prazos de renovação por colaborador" icon={<HiOutlineShieldCheck />}
        actions={<>
          <Button variant="outline" icon={<HiOutlineArrowPath />} onClick={() => kpis.refetch()}>Actualizar</Button>
          <Button variant="success" icon={<HiOutlinePlus />} onClick={() => setAssignOpen(true)}>Atribuir equipamento</Button>
        </>} />
      <KpiGrid>
        <KpiCard label="Atribuições activas" value={count(k?.activeAssignmentsCount, 'Atribuição', 'Atribuições')} hint="EPIs e ferramentas em uso" icon={<HiOutlineClipboardDocumentCheck />} tone="blue" />
        <KpiCard label="A expirar em 30d" value={count(k?.expiringSoonCount, 'Equipamento', 'Equipamentos')} hint="Exigem renovação próxima" icon={<HiOutlineExclamationCircle />} tone="amber" />
        <KpiCard label="Validade expirada" value={count(k?.expiredWorkersCount, 'Colaborador', 'Colaboradores')} hint="Situação irregular" icon={<HiOutlineExclamationTriangle />} tone="red" />
        <KpiCard label="Equipamentos" value={count(k?.totalEquipmentsCount, 'Equipamento', 'Equipamentos')} hint="Registados no catálogo" icon={<HiOutlineCube />} tone="green" />
      </KpiGrid>
      <Tabs active={tab} onChange={setTab} tabs={[
        { id: 'assignments', label: 'Atribuições a colaboradores' },
        { id: 'radar', label: 'Radar de validades expiradas' },
        { id: 'catalog', label: 'Catálogo de equipamentos' },
      ]} />
      {tab === 'assignments' && <AssignmentsTab companyId={companyId} onRenew={setRenewId} onAssign={() => setAssignOpen(true)} />}
      {tab === 'radar' && <RadarTab companyId={companyId} onRenew={setRenewId} />}
      {tab === 'catalog' && <CatalogTab companyId={companyId} />}
      <AssignmentModal open={assignOpen} companyId={companyId} onClose={() => setAssignOpen(false)} />
      <RenewalModal assignmentId={renewId} companyId={companyId} onClose={() => setRenewId(null)} />
    </>
  );
}

function AssignmentsTab({ companyId, onRenew, onAssign }: { companyId: number; onRenew: (id: number) => void; onAssign: () => void }) {
  const [search, setSearch] = useState('');
  const [status, setStatus] = useState<AssignmentStatus | ''>('');
  const [page, setPage] = useState(0);
  const [returning, setReturning] = useState<WorkerEquipmentAssignmentDTO | null>(null);
  const q = useApi([...Q, 'assignments', search, status, page], () => qualityApi.searchAssignments(companyId, status || null, null, search, page, PAGE_SIZE));
  const ret = useAction((a: WorkerEquipmentAssignmentDTO) => qualityApi.returnAssignment(a.id!, companyId, 'Devolvido ao stock'), {
    success: () => `Equipamento «${returning?.equipmentName ?? ''}» de ${returning?.employeeName ?? ''} devolvido ao stock.`,
    invalidate: [[...Q]], onSuccess: () => setReturning(null),
  });
  const cols: Column<WorkerEquipmentAssignmentDTO>[] = [
    { key: 'id', header: 'ID' },
    { key: 'employeeName', header: 'Colaborador' },
    { key: 'employeeDepartment', header: 'Departamento' },
    { key: 'equipmentCode', header: 'Código' },
    { key: 'equipmentName', header: 'Equipamento' },
    { key: 'quantity', header: 'Qtd', align: 'right' },
    { key: 'assignedDate', header: 'Entrega', render: (a) => fmtDate(a.assignedDate) },
    { key: 'expiryDate', header: 'Validade', render: (a) => fmtDate(a.expiryDate) },
    { key: 'statusLabel', header: 'Estado', render: (a) => <Badge tone={tone(a.status)}>{a.statusLabel ?? a.status}</Badge> },
    {
      key: 'actions', header: '', align: 'right', sortable: false, render: (a) => (
        <RowActions>
          <Button size="xs" variant="outline" onClick={() => printDeliverySheet(a.id!, companyId)}>Termo</Button>
          {a.status !== 'RETURNED' && a.status !== 'RENEWED' && <>
            <Button size="xs" variant="outline" onClick={() => onRenew(a.id!)}>Renovar</Button>
            <Button size="xs" variant="ghost" onClick={() => setReturning(a)}>Devolver</Button>
          </>}
        </RowActions>
      ),
    },
  ];
  return (
    <>
      <DataTable columns={cols} rows={q.data?.items} loading={q.isLoading} search={false} pageSize={PAGE_SIZE}
        toolbar={<>
          <SearchInput value={search} onChange={(v) => { setSearch(v); setPage(0); }} placeholder="Pesquisar colaborador / equipamento…" className="w-72" />
          <Select value={status} onChange={(e) => { setStatus(e.target.value as AssignmentStatus | ''); setPage(0); }} placeholder="Todos os estados" options={STATUS_FILTER} />
          <Button variant="success" icon={<HiOutlinePlus />} onClick={onAssign}>Atribuir</Button>
        </>} />
      <Pager page={page} totalPages={q.data?.totalPages ?? 0} totalElements={q.data?.totalElements} onChange={setPage} />
      <ConfirmDialog open={!!returning} onClose={() => setReturning(null)} loading={ret.isPending} tone="primary" title="Devolver equipamento" confirmLabel="Devolver"
        message={`Registar a devolução de «${returning?.equipmentName ?? ''}» de ${returning?.employeeName ?? ''} ao stock?`}
        onConfirm={() => returning && ret.mutate(returning)} />
    </>
  );
}

type RadarRow = ExpiredEquipmentItemDTO & { employeeName?: string | null; employeeDepartment?: string | null };

function RadarTab({ companyId, onRenew }: { companyId: number; onRenew: (id: number) => void }) {
  const q = useApi([...Q, 'expired-workers'], () => qualityApi.getExpiredWorkerAlerts(companyId));
  const rows = useMemo<RadarRow[]>(() => (q.data ?? []).flatMap((a) => (a.items ?? []).map((i) => ({ ...i, employeeName: a.employeeName, employeeDepartment: a.employeeDepartment }))), [q.data]);
  const workers = q.data?.length ?? 0;
  const cols: Column<RadarRow>[] = [
    { key: 'employeeName', header: 'Colaborador' },
    { key: 'employeeDepartment', header: 'Departamento' },
    { key: 'equipment', header: 'Equipamento', value: (r) => `${r.equipmentCode ?? ''} - ${r.equipmentName ?? ''}` },
    { key: 'assignedDate', header: 'Entrega', render: (r) => fmtDate(r.assignedDate) },
    { key: 'expiryDate', header: 'Validade', render: (r) => fmtDate(r.expiryDate) },
    {
      key: 'daysOverdueOrRemaining', header: 'Atraso / prazo', align: 'right',
      render: (r) => <span className={r.daysOverdueOrRemaining < 0 ? 'font-medium text-red-600' : 'text-amber-600'}>{r.daysOverdueOrRemaining < 0 ? `${Math.abs(r.daysOverdueOrRemaining)} dias atrasado` : `${r.daysOverdueOrRemaining} dias restantes`}</span>,
    },
    { key: 'statusLabel', header: 'Estado', render: (r) => <Badge tone={tone(r.status)}>{r.statusLabel ?? r.status}</Badge> },
    {
      key: 'actions', header: '', align: 'right', sortable: false, render: (r) => (
        <RowActions>
          <Button size="xs" variant="outline" onClick={() => printDeliverySheet(r.assignmentId!, companyId)}>Termo</Button>
          <Button size="xs" onClick={() => onRenew(r.assignmentId!)}>Renovar</Button>
        </RowActions>
      ),
    },
  ];
  return (
    <>
      <p className="mb-3 text-sm text-slate-600 dark:text-slate-300">{count(workers, 'colaborador', 'colaboradores')} com {count(rows.length, 'equipamento expirado', 'equipamentos expirados')}</p>
      <DataTable columns={cols} rows={rows} rowKey={(r) => r.assignmentId ?? 0} loading={q.isLoading} searchPlaceholder="Pesquisar colaborador ou equipamento…"
        empty={<EmptyState title="Sem validades expiradas" description="Todos os colaboradores têm os equipamentos dentro do prazo." />} />
    </>
  );
}

function CatalogTab({ companyId }: { companyId: number }) {
  const [search, setSearch] = useState('');
  const [page, setPage] = useState(0);
  const [editing, setEditing] = useState<EquipmentDTO | null>(null);
  const [formOpen, setFormOpen] = useState(false);
  const q = useApi([...Q, 'equipments', search, page], () => qualityApi.searchEquipments(companyId, search, page, PAGE_SIZE));
  const open = (e: EquipmentDTO | null) => { setEditing(e); setFormOpen(true); };
  const cols: Column<EquipmentDTO>[] = [
    { key: 'id', header: 'ID' },
    { key: 'code', header: 'Código' },
    { key: 'name', header: 'Nome do equipamento' },
    { key: 'categoryLabel', header: 'Categoria', value: (e) => e.categoryLabel ?? (e.category ? CATEGORY_LABELS[e.category] : null) },
    { key: 'periodValue', header: 'Prazo de validade', value: (e) => `${e.periodValue} ${e.periodUnitLabel ?? ''}` },
    { key: 'warningDaysBefore', header: 'Aviso prévio', value: (e) => `${e.warningDaysBefore} dias` },
    { key: 'active', header: 'Estado', render: (e) => <Badge tone={e.active ? 'green' : 'slate'}>{e.active ? 'Activo' : 'Inactivo'}</Badge> },
    { key: 'actions', header: '', align: 'right', sortable: false, render: (e) => <RowActions><Button size="xs" variant="outline" onClick={() => open(e)}>Editar</Button></RowActions> },
  ];
  return (
    <>
      <DataTable columns={cols} rows={q.data?.items} loading={q.isLoading} search={false} pageSize={PAGE_SIZE} onRowClick={open}
        toolbar={<>
          <SearchInput value={search} onChange={(v) => { setSearch(v); setPage(0); }} placeholder="Pesquisar por código ou nome…" className="w-72" />
          <Button variant="success" icon={<HiOutlinePlus />} onClick={() => open(null)}>Novo equipamento</Button>
        </>} />
      <Pager page={page} totalPages={q.data?.totalPages ?? 0} totalElements={q.data?.totalElements} onChange={setPage} />
      <EquipmentFormModal open={formOpen} equipment={editing} companyId={companyId} onClose={() => setFormOpen(false)} />
    </>
  );
}
