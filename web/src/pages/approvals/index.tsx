/**
 * Centro de Aprovações — ApprovalsPanel do desktop.
 * KPIs, pedidos pendentes (abrir/decidir) e histórico de decisões.
 */
import { useMemo, useState } from 'react';
import {
  HiArrowPath, HiOutlineBanknotes, HiOutlineCheckCircle, HiOutlineClipboardDocumentCheck, HiOutlineClock, HiOutlineScale, HiOutlineXCircle,
} from 'react-icons/hi2';
import { Badge, Button, DataTable, ErrorState, KpiCard, KpiGrid, PageHeader, Select, Tabs, useTab, type Column } from '@/components/ui';
import { useApi } from '@/hooks/api';
import { approvalsApi } from '@/api/modules/approvals';
import type { ApprovalRequestDTO } from '@/contracts/generated';
import { fmtMoney } from '@/lib/format';
import { ApprovalDetailsDialog } from './ApprovalDetailsDialog';
import { ApprovalsHistoryView } from './ApprovalsHistoryView';
import { humanRole, humanType } from './shared';

export default function ApprovalsPage() {
  const [tab, setTab] = useTab('pending');
  const pending = useApi(['approvals', 'pending'], approvalsApi.getPendingRequests);
  const all = useApi(['approvals', 'all'], approvalsApi.getAllRequests);
  const [role, setRole] = useState('');
  const [selected, setSelected] = useState<ApprovalRequestDTO | null>(null);
  const [deciding, setDeciding] = useState<ApprovalRequestDTO | null>(null);

  const pendingList = useMemo(() => pending.data ?? [], [pending.data]);
  const history = useMemo(() => all.data ?? [], [all.data]);
  const pendingAmount = pendingList.reduce((s, r) => s + (r.amount ?? 0), 0);
  const approved = history.filter((r) => r.status === 'APPROVED').length;
  const rejected = history.filter((r) => r.status === 'REJECTED').length;
  const filtered = useMemo(() => pendingList.filter((r) => !role || r.requiredRole === role), [pendingList, role]);

  const refresh = () => { pending.refetch(); all.refetch(); setSelected(null); };

  const columns: Column<ApprovalRequestDTO>[] = [
    { key: 'id', header: 'ID' },
    { key: 'documentType', header: 'Documento', value: (r) => `${humanType(r.documentType)} #${r.documentId ?? ''}` },
    { key: 'submitter', header: 'Submissor' },
    { key: 'amount', header: 'Valor', align: 'right', render: (r) => fmtMoney(r.amount) },
    { key: 'requiredRole', header: 'Perfil Requerido', render: (r) => <Badge tone="blue">{humanRole(r.requiredRole)}</Badge> },
    {
      key: 'actions', header: '', align: 'right', sortable: false,
      render: (r) => <Button size="xs" icon={<HiOutlineScale />} onClick={(e) => { e.stopPropagation(); setDeciding(r); }}>Decidir</Button>,
    },
  ];

  const error = pending.error ?? all.error;

  return (
    <>
      <PageHeader title="Aprovações" subtitle="Governança, limites e aprovação de documentos" icon={<HiOutlineClipboardDocumentCheck />} />
      <KpiGrid>
        <KpiCard label="Pedidos Pendentes" value={pendingList.length} hint="Aguardam decisão" icon={<HiOutlineClock />} tone="amber" />
        <KpiCard label="Valor em Análise" value={fmtMoney(pendingAmount)} hint="Montante sob validação" icon={<HiOutlineBanknotes />} tone="blue" />
        <KpiCard label="Pedidos Aprovados" value={approved} hint="Decisões favoráveis" icon={<HiOutlineCheckCircle />} tone="green" />
        <KpiCard label="Pedidos Rejeitados" value={rejected} hint="Devolvidos com motivo" icon={<HiOutlineXCircle />} tone="red" />
      </KpiGrid>

      {error && <div className="mb-4"><ErrorState error={new Error(`Não foi possível carregar as aprovações. ${error.message}`)} onRetry={refresh} /></div>}

      <Tabs active={tab} onChange={setTab} tabs={[
        { id: 'pending', label: 'Pendentes', icon: <HiOutlineClock /> },
        { id: 'history', label: 'Histórico', icon: <HiOutlineClipboardDocumentCheck /> },
      ]} />

      {tab === 'pending' ? (
        <DataTable columns={columns} rows={filtered} loading={pending.isLoading} searchPlaceholder="Documento ou submissor…"
          onRowClick={(r) => (selected?.id === r.id ? setDeciding(r) : setSelected(r))} selectedKey={selected?.id ?? null}
          empty={<div className="py-10 text-center text-sm text-muted">Sem pedidos a aguardar decisão.</div>}
          toolbar={<>
            <Select value={role} onChange={(e) => setRole(e.target.value)} placeholder="Todos os perfis"
              options={[{ value: 'ADMIN', label: humanRole('ADMIN') }, { value: 'MANAGER', label: humanRole('MANAGER') }]} />
            <Button variant="outline" size="sm" icon={<HiArrowPath />} onClick={refresh}>Actualizar</Button>
            <Button size="sm" icon={<HiOutlineScale />} disabled={!selected} title={selected ? 'Decidir pedido seleccionado' : 'Seleccione um pedido pendente para decidir'}
              onClick={() => selected && setDeciding(selected)}>Abrir / Decidir</Button>
          </>} />
      ) : (
        <ApprovalsHistoryView history={history} loading={all.isLoading} onRefresh={refresh} />
      )}

      {deciding && <ApprovalDetailsDialog request={deciding} onClose={() => { setDeciding(null); setSelected(null); }} />}
    </>
  );
}
