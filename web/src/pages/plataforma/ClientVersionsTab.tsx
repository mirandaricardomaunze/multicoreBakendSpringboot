/** Versões dos Clientes — PlatformClientVersionsView. */
import { HiArrowPath } from 'react-icons/hi2';
import { Button, DataTable, ErrorState, type Column } from '@/components/ui';
import { useApi } from '@/hooks/api';
import { platformApi } from '@/api/modules/platform';
import type { ClientVersionUsageDTO } from '@/contracts/generated';
import { fmtDateTime } from '@/lib/format';

export function ClientVersionsTab() {
  const q = useApi(['platform', 'client-versions'], platformApi.listClientVersions);
  const list = q.data ?? [];
  const versions = [...new Set(list.map((u) => u.clientVersion ?? ''))].sort();
  const columns: Column<ClientVersionUsageDTO>[] = [
    { key: 'companyName', header: 'Empresa' },
    { key: 'clientVersion', header: 'Versão' },
    { key: 'lastSeenAt', header: 'Último acesso', render: (u) => fmtDateTime(u.lastSeenAt) },
    { key: 'lastUsername', header: 'Utilizador', value: (u) => u.lastUsername ?? '—' },
    { key: 'firstSeenAt', header: 'Visto pela 1.ª vez', render: (u) => fmtDateTime(u.firstSeenAt) },
  ];
  if (q.error) return <ErrorState error={q.error} onRetry={() => q.refetch()} />;
  return (
    <>
      <DataTable columns={columns} rows={list} loading={q.isLoading} rowKey={(u, i) => `${u.companyId}-${u.clientVersion}-${i}`}
        searchPlaceholder="Empresa, versão ou utilizador…"
        toolbar={<Button size="sm" variant="outline" icon={<HiArrowPath />} onClick={() => q.refetch()}>Actualizar</Button>} />
      <p className="mt-2 text-sm text-slate-600 dark:text-slate-300">
        {list.length === 0 ? 'Ainda não foi registada nenhuma versão. Os clientes identificam-se ao usar o sistema.'
          : <><b>{list.length} {list.length === 1 ? 'registo' : 'registos'}</b> · <b>{versions.length} {versions.length === 1 ? 'versão' : 'versões diferentes'}</b> em uso: {versions.join(', ')}</>}
      </p>
    </>
  );
}
