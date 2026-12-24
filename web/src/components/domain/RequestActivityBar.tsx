/**
 * Indicador global de pedidos ao servidor:
 *  - barra fina laranja no topo enquanto houver um pedido em curso (só aparece após 400 ms, para não piscar);
 *  - aviso "O servidor está a demorar" quando um pedido passa dos 10 segundos.
 * Complementa o estado de cada botão e tabela; serve sobretudo as actualizações em segundo plano.
 */
import { useEffect, useState } from 'react';
import { useRequestActivity } from '@/api/activity';
import { Spinner } from '@/components/ui';

export const ACTIVITY_BAR_DELAY_MS = 400;
export const SLOW_REQUEST_MS = 10_000;

export function RequestActivityBar() {
  const { pending, oldestStartedAt } = useRequestActivity();
  const [now, setNow] = useState(() => Date.now());

  useEffect(() => {
    if (!pending) return;
    setNow(Date.now());
    const id = window.setInterval(() => setNow(Date.now()), 250);
    return () => window.clearInterval(id);
  }, [pending]);

  const elapsed = oldestStartedAt === null ? 0 : now - oldestStartedAt;
  const busy = pending > 0 && elapsed >= ACTIVITY_BAR_DELAY_MS;
  const slow = pending > 0 && elapsed >= SLOW_REQUEST_MS;

  return (
    <>
      <div role="progressbar" aria-label="A comunicar com o servidor" aria-hidden={!busy} data-testid="request-activity-bar"
        className={`pointer-events-none fixed inset-x-0 top-0 z-[10000] h-[3px] overflow-hidden transition-opacity duration-200 ${busy ? 'opacity-100' : 'opacity-0'}`}>
        {busy && <div className="request-activity-bar h-full w-1/3 bg-logo-orange" />}
      </div>
      <div role="status" aria-live="polite" className="pointer-events-none fixed inset-x-0 bottom-4 z-[10000] flex justify-center px-3">
        {slow && (
          <div data-testid="request-slow-notice"
            className="flex items-center gap-2 rounded-full bg-logo-navy px-4 py-2 text-sm text-white shadow-lg">
            <Spinner className="h-4 w-4 text-logo-orange" />
            O servidor está a demorar, aguarde…
          </div>
        )}
      </div>
    </>
  );
}
