import { HiOutlineBuildingOffice2, HiChevronRight, HiOutlineArrowRightOnRectangle } from 'react-icons/hi2';
import { useSession } from '@/auth/session';
import { ROLE_LABELS } from '@/lib/labels';
import { Button, Logo } from '@/components/ui';

/** Escolha da empresa quando o utilizador tem acesso a várias (MainFrameCompanySelector). */
export default function CompanyPicker() {
  const { companies, selectCompany, signOut, displayName } = useSession();
  return (
    <div className="flex min-h-dvh items-center justify-center bg-app p-4">
      <div className="w-full max-w-lg animate-pop">
        <div className="mb-6 flex items-center gap-3">
          <Logo size={44} />
          <div>
            <h1 className="text-xl font-bold tracking-tight text-fg">Olá, {displayName}</h1>
            <p className="text-sm text-muted">Escolha a empresa com que vai trabalhar.</p>
          </div>
        </div>
        <div className="card overflow-hidden">
          {companies.length === 0 && <p className="m-4 rounded-lg bg-amber-50 p-3 text-sm text-amber-800 dark:bg-amber-500/10 dark:text-amber-300">Este utilizador não tem acesso a nenhuma empresa.</p>}
          <ul className="divide-y divide-hairline">
            {companies.map((c) => (
              <li key={c.id}>
                <button type="button" onClick={() => selectCompany(c.id!)} className="group flex w-full items-center gap-4 px-4 py-3.5 text-left transition hover:bg-brand-500/[.05]">
                  <span className="flex h-10 w-10 shrink-0 items-center justify-center rounded-xl bg-brand-500/10 text-brand-600 dark:text-brand-400"><HiOutlineBuildingOffice2 className="h-5 w-5" /></span>
                  <span className="min-w-0 flex-1"><span className="block truncate font-semibold text-fg">{c.name}</span><span className="text-xs text-muted">{ROLE_LABELS[c.role ?? ''] ?? c.role}</span></span>
                  <HiChevronRight className="h-5 w-5 text-muted transition group-hover:translate-x-0.5 group-hover:text-brand-500" />
                </button>
              </li>
            ))}
          </ul>
        </div>
        <Button variant="ghost" className="mt-4" icon={<HiOutlineArrowRightOnRectangle />} onClick={signOut}>Terminar sessão</Button>
      </div>
    </div>
  );
}
