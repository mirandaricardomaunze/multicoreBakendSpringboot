/**
 * Avisos (toasts) — WEB_UI_CONSISTENCY_SPEC §12. Um só desenho para toda a aplicação: cor e ícone pelo tipo,
 * título curto, texto, botão Fechar e barra do tempo que falta (pára com o rato por cima). As páginas continuam a
 * chamar toast.success / toast.error / toast() (informação) e toastWarning(); o aspecto vem todo daqui.
 */
import type { ReactNode } from 'react';
import toast, { Toaster, type Toast } from 'react-hot-toast';
import { HiOutlineCheckCircle, HiOutlineExclamationTriangle, HiOutlineInformationCircle, HiOutlineXCircle, HiXMark } from 'react-icons/hi2';
import { cn } from '@/lib/cn';
import { Spinner } from './feedback';

type Kind = 'success' | 'error' | 'warning' | 'info' | 'loading';

const KINDS: Record<Kind, { title: string; icon: ReactNode; accent: string; bar: string }> = {
  success: { title: 'Concluído', icon: <HiOutlineCheckCircle />, accent: 'text-emerald-600 bg-emerald-500/10 dark:text-emerald-400', bar: 'bg-emerald-500' },
  error: { title: 'Não foi possível concluir', icon: <HiOutlineXCircle />, accent: 'text-red-600 bg-red-500/10 dark:text-red-400', bar: 'bg-red-500' },
  warning: { title: 'Atenção', icon: <HiOutlineExclamationTriangle />, accent: 'text-amber-600 bg-amber-500/10 dark:text-amber-400', bar: 'bg-amber-500' },
  info: { title: 'Informação', icon: <HiOutlineInformationCircle />, accent: 'text-sky-600 bg-sky-500/10 dark:text-sky-400', bar: 'bg-sky-500' },
  loading: { title: 'A processar…', icon: <Spinner className="h-4 w-4" />, accent: 'text-brand-600 bg-brand-500/10', bar: 'bg-brand-500' },
};

/** Duração por tipo: um erro fica mais tempo para dar para ler. */
const DURATION: Record<Kind, number> = { success: 4000, info: 5000, warning: 6000, error: 7000, loading: Infinity };
const WARNING = 'toast-warning';

const kindOf = (t: Toast): Kind =>
  t.type === 'success' ? 'success' : t.type === 'error' ? 'error' : t.type === 'loading' ? 'loading' : t.className === WARNING ? 'warning' : 'info';

function AppToast({ t }: { t: Toast }) {
  const kind = kindOf(t);
  const k = KINDS[kind];
  const message = typeof t.message === 'function' ? t.message(t) : t.message;
  return (
    <div {...t.ariaProps} role={kind === 'error' ? 'alert' : 'status'}
      className={cn('pointer-events-auto relative flex w-[min(400px,calc(100vw-1.5rem))] items-start gap-3 overflow-hidden rounded-xl border border-hairline bg-surface p-3 pr-2 text-fg shadow-lift',
        t.visible ? 'animate-toast-in' : 'animate-toast-out')}>
      <span className={cn('grid h-8 w-8 shrink-0 place-items-center rounded-lg [&>svg]:h-5 [&>svg]:w-5', k.accent)} aria-hidden>{k.icon}</span>
      <div className="min-w-0 flex-1 pt-0.5">
        <p className="text-sm font-semibold leading-5">{k.title}</p>
        <div data-toast-message className="mt-0.5 break-words text-sm leading-5 text-muted">{message}</div>
      </div>
      {kind !== 'loading' && (
        <button type="button" onClick={() => toast.dismiss(t.id)} aria-label="Fechar aviso" title="Fechar"
          className="grid h-7 w-7 shrink-0 place-items-center rounded-md text-muted transition hover:bg-chrome-fill hover:text-fg">
          <HiXMark className="h-4 w-4" />
        </button>
      )}
      {Number.isFinite(t.duration) && (
        <span className={cn('toast-progress absolute bottom-0 left-0 h-[3px] w-full origin-left', k.bar)} style={{ animationDuration: `${t.duration}ms` }} aria-hidden />
      )}
    </div>
  );
}

/** Contentor único dos avisos (no topo à direita; no telemóvel ocupa a largura do ecrã). */
export function AppToaster() {
  return (
    <Toaster position="top-right" gutter={10} containerClassName="app-toaster" containerStyle={{ top: 60, right: 12, left: 12 }}
      toastOptions={{ duration: DURATION.info, success: { duration: DURATION.success }, error: { duration: DURATION.error }, loading: { duration: DURATION.loading } }}>
      {(t) => <AppToast t={t} />}
    </Toaster>
  );
}

/** Aviso de atenção (âmbar). Sucesso/erro: toast.success / toast.error; informação: toast(). */
export function toastWarning(message: string, duration = DURATION.warning) {
  toast(message, { duration, className: WARNING });
}
