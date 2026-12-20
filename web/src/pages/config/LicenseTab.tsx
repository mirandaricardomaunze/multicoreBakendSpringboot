/** Contrato de Licença — LicenseAcceptanceDialog / LicenseApiClient do desktop. */
import { useState } from 'react';
import { HiOutlineCheckBadge } from 'react-icons/hi2';
import { Button, Card, Checkbox, ErrorState, Loading } from '@/components/ui';
import { useAction, useApi } from '@/hooks/api';
import { licenseApi } from '@/api/modules/license';
import { fmtDateTime } from '@/lib/format';

export function LicenseTab() {
  const q = useApi(['config', 'license'], licenseApi.currentTerms);
  const [authority, setAuthority] = useState(false);
  const accept = useAction(() => licenseApi.accept(q.data!), { success: 'Aceitação do contrato registada.', invalidate: [['config', 'license']] });
  if (q.isLoading) return <Loading label="A carregar o contrato vigente…" />;
  if (q.error) return <ErrorState error={new Error(`Não foi possível verificar o contrato vigente. ${q.error.message}`)} onRetry={() => q.refetch()} />;
  const t = q.data!;
  return (
    <Card title={t.title || 'Contrato de Licença do Utilizador Final'} actions={<span className="text-xs text-muted">Versão {t.version ?? '—'}</span>}>
      {t.accepted ? (
        <div className="mb-3 flex items-center gap-2 rounded-lg bg-emerald-50 px-3 py-2 text-sm text-emerald-700 dark:bg-emerald-900/30 dark:text-emerald-300">
          <HiOutlineCheckBadge className="h-5 w-5" /> Contrato aceite{t.acceptedBy ? ` por ${t.acceptedBy}` : ''}{t.acceptedAt ? ` em ${fmtDateTime(t.acceptedAt)}` : ''}.
        </div>
      ) : (
        <p className="mb-3 text-sm text-amber-700 dark:text-amber-400">Leia o contrato até ao fim para poder aceitar.</p>
      )}
      <pre className="max-h-[55vh] overflow-y-auto whitespace-pre-wrap rounded-lg border border-hairline bg-thead p-4 font-sans text-sm">{t.content}</pre>
      {!t.accepted && (
        <div className="mt-3 flex flex-wrap items-center justify-between gap-3">
          <Checkbox label="Li o contrato e possuo poderes para o aceitar em nome da empresa." checked={authority} onChange={setAuthority} />
          <Button disabled={!authority} loading={accept.isPending} onClick={() => accept.mutate()}>Concordar e continuar</Button>
        </div>
      )}
    </Card>
  );
}
