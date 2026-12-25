/**
 * Notificações — NotificationsPanel do desktop.
 * Alertas operacionais da empresa activa; leitura guardada no navegador (localStorage).
 * Actualiza sozinha quando o contador de alterações da empresa (/api/changes) muda.
 */
import { useEffect, useMemo, useRef, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import toast from 'react-hot-toast';
import { HiArrowPath, HiOutlineArrowTopRightOnSquare, HiOutlineBell, HiOutlineCheck } from 'react-icons/hi2';
import { Badge, Button, DataTable, DetailList, ErrorState, Modal, PageHeader, Select, type Column, ActionMenu } from '@/components/ui';
import { useApi } from '@/hooks/api';
import { notificationsApi } from '@/api/modules/notifications';
import { useActiveCompany, useSession } from '@/auth/session';
import { loadNotifications, type NotificationItem } from './feed';
import { keyOf, useReadStore } from './readStore';

const READ_LABEL = 'Lida';
const UNREAD_LABEL = 'Por ler';
const TYPE_FILTERS = ['Aprovações', 'Stock', 'Validades', 'Assinatura'];

function summaryText(total: number, unread: number) {
  if (total === 0) return 'Não há notificações pendentes.';
  if (unread === 0) return total === 1 ? '1 notificação, já lida.' : `${total} notificações, todas lidas.`;
  return `${unread} por ler de ${total}${total === 1 ? ' notificação.' : ' notificações.'}`;
}

export default function NotificationsPage() {
  const navigate = useNavigate();
  const companyId = useSession((s) => s.activeCompanyId);
  const role = useActiveCompany()?.role ?? null;
  const superAdmin = useSession((s) => s.superAdmin);
  const store = useReadStore();
  const feed = useApi(['notifications', 'feed', role, superAdmin], () => loadNotifications(companyId, role, superAdmin));
  const changes = useApi(['notifications', 'changes'], notificationsApi.changes, { refetchInterval: 5_000, retry: false });
  const lastVersion = useRef<string | null>(null);
  const [type, setType] = useState('');
  const [readState, setReadState] = useState('');
  const [selected, setSelected] = useState<NotificationItem | null>(null);
  const [peek, setPeek] = useState<NotificationItem | null>(null);

  // AutoRefreshCoordinator: recarrega quando o contador de alterações muda.
  useEffect(() => {
    const v = changes.data ? `${changes.data.epoch ?? ''}:${changes.data.version}` : null;
    if (v && lastVersion.current && v !== lastVersion.current) feed.refetch();
    if (v) lastVersion.current = v;
  }, [changes.data, feed]);

  const items = useMemo(() => feed.data ?? [], [feed.data]);
  const unread = store.unreadCount(items);
  const rows = useMemo(() => items.filter((i) =>
    (!type || i.type === type) && (!readState || (readState === READ_LABEL) === store.isRead(i))), [items, type, readState, store]);

  const open = (i: NotificationItem | null) => {
    if (!i) return toast.error('Seleccione uma notificação — escolha uma notificação para abrir o respectivo módulo.');
    navigate(`/${i.moduleCard}`);
  };
  const markSelected = () => {
    if (!selected) return toast.error('Seleccione uma notificação — escolha uma notificação para marcar como lida.');
    store.markRead(selected);
  };

  const columns: Column<NotificationItem>[] = [
    { key: 'type', header: 'Tipo', wideOnly: true, render: (i) => <Badge tone={i.priority >= 3 ? 'red' : 'amber'}>{i.type}</Badge> },
    { key: 'title', header: 'Notificação', render: (i) => <span className={store.isRead(i) ? '' : 'font-semibold'}>{i.title}</span> },
    { key: 'detail', header: 'Detalhes', wideOnly: true, className: 'max-w-md truncate' },
    { key: 'when', header: 'Data / Estado' },
    { key: 'read', header: 'Leitura', value: (i) => (store.isRead(i) ? READ_LABEL : UNREAD_LABEL),
      render: (i) => <Badge tone={store.isRead(i) ? 'slate' : 'blue'}>{store.isRead(i) ? READ_LABEL : UNREAD_LABEL}</Badge> },
  ];

  return (
    <>
      <PageHeader title="Notificações" icon={<HiOutlineBell />}
        subtitle={feed.isLoading ? 'A carregar notificações…' : feed.error ? 'Não foi possível carregar as notificações.' : summaryText(items.length, unread)} />
      {feed.error ? <ErrorState error={feed.error} onRetry={() => feed.refetch()} /> : (
        <DataTable columns={columns} rows={rows} loading={feed.isLoading} rowKey={(i) => keyOf(i)} searchPlaceholder="Pesquisar notificações…"
          selectedKey={selected ? keyOf(selected) : null}
          onRowClick={(i) => (selected && keyOf(selected) === keyOf(i) ? setPeek(i) : setSelected(i))}
          empty={<div className="py-10 text-center text-sm text-muted">Sem notificações.</div>}
          toolbar={<>
            <Select value={type} onChange={(e) => setType(e.target.value)} placeholder="Todos os tipos" options={TYPE_FILTERS.map((t) => ({ value: t, label: t }))} />
            <Select value={readState} onChange={(e) => setReadState(e.target.value)} placeholder="Lidas e por ler"
              options={[{ value: UNREAD_LABEL, label: UNREAD_LABEL }, { value: READ_LABEL, label: READ_LABEL }]} />
            <Button size="sm" variant="outline" icon={<HiArrowPath />} loading={feed.isFetching} onClick={() => feed.refetch()}>Actualizar</Button>
            <ActionMenu label="Acções">
              <Button size="sm" variant="outline" icon={<HiOutlineCheck />} onClick={markSelected}>Marcar como lida</Button>
              <Button size="sm" variant="outline" icon={<HiOutlineCheck />} disabled={unread === 0} onClick={() => store.markAllRead(items)}>Marcar todas como lidas</Button>
              <Button size="sm" icon={<HiOutlineArrowTopRightOnSquare />} onClick={() => open(selected)}>Abrir módulo</Button>
            </ActionMenu>
          </>} />
      )}
      <Modal open={!!peek} onClose={() => setPeek(null)} size="sm" title={peek?.title ?? ''}
        footer={<>
          <Button variant="outline" onClick={() => { if (peek) store.markRead(peek); setPeek(null); }}>Marcar como lida</Button>
          <Button icon={<HiOutlineArrowTopRightOnSquare />} onClick={() => open(peek)}>Abrir Módulo</Button>
        </>}>
        {peek && <DetailList items={[
          ['Tipo', peek.type], ['Data / Estado', peek.when || '—'], ['Leitura', store.isRead(peek) ? READ_LABEL : UNREAD_LABEL],
        ]} />}
        {peek && <p className="mt-3 whitespace-pre-wrap text-sm">{peek.detail}</p>}
      </Modal>
    </>
  );
}
