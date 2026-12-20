/** Gráficos simples em CSS — equivalentes a SimpleBarChart / ShareBarChart do desktop (sem dependências). */
import { fmtMoney } from '@/lib/format';

export interface ChartDatum { label: string; value: number; color: string }

const NEXT_STEP_HINT = 'Registe uma venda no POS ou escolha outro período.';

export function hasData(values: number[]) {
  return values.some((v) => v > 0);
}

/** Barras verticais com o valor de cada série. */
export function SimpleBarChart({ title, data }: { title: string; data: ChartDatum[] }) {
  const max = Math.max(0, ...data.map((d) => d.value));
  return (
    <div>
      <h3 className="mb-3 text-sm font-semibold text-slate-700 dark:text-slate-200">{title}</h3>
      {max <= 0 ? <p className="py-10 text-center text-sm text-muted">{NEXT_STEP_HINT}</p> : (
        <div className="flex h-48 items-end gap-6 px-2" role="img" aria-label={title}>
          {data.map((d) => (
            <div key={d.label} className="flex h-full flex-1 flex-col items-center justify-end gap-1">
              <span className="text-xs font-semibold text-slate-700 dark:text-slate-200">{fmtMoney(d.value)}</span>
              <div className="w-full max-w-[64px] rounded-t-md" title={`${d.label}: ${fmtMoney(d.value)}`}
                style={{ height: `${Math.max(2, (d.value / max) * 100)}%`, background: d.color }} />
              <span className="text-xs text-muted">{d.label}</span>
            </div>
          ))}
        </div>
      )}
    </div>
  );
}

/** Barras horizontais de quota (substituem as tartes no desktop — DA-14). */
export function ShareBarChart({ title, data }: { title: string; data: ChartDatum[] }) {
  const total = data.reduce((s, d) => s + Math.max(0, d.value), 0);
  return (
    <div>
      <h3 className="mb-3 text-sm font-semibold text-slate-700 dark:text-slate-200">{title}</h3>
      {total <= 0 ? <p className="py-10 text-center text-sm text-muted">{NEXT_STEP_HINT}</p> : (
        <div className="space-y-3">
          {data.map((d) => {
            const pct = (Math.max(0, d.value) / total) * 100;
            return (
              <div key={d.label}>
                <div className="mb-1 flex justify-between text-xs">
                  <span className="font-medium text-slate-600 dark:text-slate-300">{d.label}</span>
                  <span className="text-muted">{fmtMoney(d.value)} · {pct.toFixed(0)}%</span>
                </div>
                <div className="h-3 w-full overflow-hidden rounded-full bg-slate-100 dark:bg-slate-800">
                  <div className="h-full rounded-full" style={{ width: `${pct}%`, background: d.color }} />
                </div>
              </div>
            );
          })}
        </div>
      )}
    </div>
  );
}
