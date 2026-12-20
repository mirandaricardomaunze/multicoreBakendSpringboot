/**
 * Aceitação do contrato de licença — equivalente a `DesktopLauncher.ensureLicenseAccepted()` + `LicenseAcceptanceDialog`.
 * O backend recusa (403) todos os pedidos da empresa até o contrato em vigor estar aceite, por isso a web
 * verifica-o logo depois de escolher a empresa, como o desktop faz depois do login.
 */
import { useState, type ReactNode } from 'react';
import { HiOutlineDocumentCheck } from 'react-icons/hi2';
import { useQueryClient } from '@tanstack/react-query';
import { Button, Checkbox, ErrorState, Loading } from '@/components/ui';
import { useAction, useApi } from '@/hooks/api';
import { licenseApi, REPRESENTATION_DECLARATION } from '@/api/modules/license';
import { logout } from '@/auth/authApi';
import { useSession } from '@/auth/session';

export default function LicenseGate({ children }: { children: ReactNode }) {
  const superAdmin = useSession((s) => s.superAdmin);
  const signOut = useSession((s) => s.signOut);
  const qc = useQueryClient();
  const [declared, setDeclared] = useState(false);
  const terms = useApi(['license', 'current'], licenseApi.currentTerms, { enabled: !superAdmin, staleTime: Infinity, retry: false });
  const accept = useAction(licenseApi.accept, { success: 'Contrato de licença aceite.', invalidate: [['license']] });

  if (superAdmin) return <>{children}</>;
  if (terms.isLoading) return <div className="flex min-h-screen items-center justify-center"><Loading label="A verificar o contrato de licença…" /></div>;
  // Como o desktop: se não for possível ler o contrato, não bloqueia (o backend continua a decidir).
  if (terms.error || !terms.data || terms.data.accepted) {
    if (terms.error) console.warn('Não foi possível ler o contrato de licença', terms.error);
    return <>{children}</>;
  }

  const leave = async () => { await logout(); qc.clear(); signOut(); };
  const t = terms.data;
  return (
    <div className="flex min-h-dvh items-center justify-center bg-app p-3 sm:p-6">
      <div className="card flex max-h-[94dvh] w-full max-w-3xl animate-pop flex-col overflow-hidden shadow-modal">
        <div className="flex items-center gap-3 border-b border-hairline px-5 py-4 sm:px-6"><span className="flex h-10 w-10 shrink-0 items-center justify-center rounded-xl bg-gradient-to-br from-accent to-brand-500 text-white"><HiOutlineDocumentCheck className="h-5 w-5" /></span><div className="min-w-0">
          <h1 className="truncate text-lg font-bold text-fg">{t.title ?? 'Contrato de Licença'}</h1>
          <p className="text-xs text-muted">Versão {t.version} — tem de ser aceite antes de usar o sistema nesta empresa.</p>
        </div></div>
        <pre className="min-h-0 flex-1 overflow-y-auto whitespace-pre-wrap bg-thead/40 px-5 py-4 font-sans text-[13px] leading-relaxed text-fg/85 sm:px-6">{t.content}</pre>
        <div className="space-y-3 border-t border-hairline px-5 py-4 sm:px-6">
          {accept.error && <ErrorState error={accept.error} />}
          <Checkbox label={REPRESENTATION_DECLARATION} checked={declared} onChange={setDeclared} />
          <div className="flex flex-col-reverse gap-2 sm:flex-row sm:justify-end">
            <Button variant="outline" onClick={leave}>Recusar e sair</Button>
            <Button disabled={!declared} loading={accept.isPending} onClick={() => accept.mutate(t)}>Aceitar contrato</Button>
          </div>
        </div>
      </div>
    </div>
  );
}
