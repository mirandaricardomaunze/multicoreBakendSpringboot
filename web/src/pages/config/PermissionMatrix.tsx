/** Permission matrix, area × action, drawn from the server's catalogue (docs/PERMISSOES_PROFISSIONAIS_SPEC.md §5.6). */
import { useState } from 'react';
import { EmptyState, Input, SearchInput } from '@/components/ui';
import type { PermissionActionDTO, PermissionAreaDTO, PermissionMatrixDTO } from '@/contracts/generated';
import { cn } from '@/lib/cn';
import { differsFromBase, permissionKey, type PermissionKeys } from './rolePermissions';

interface PermissionMatrixProps {
  matrix: PermissionMatrixDTO;
  granted: PermissionKeys;
  /** Permissions of the base role it started from; null for a base role, which has nothing to be compared with. */
  base: PermissionKeys | null;
  /** Without it the matrix is read-only. */
  onToggle?: (key: string) => void;
}

export function PermissionMatrix({ matrix, granted, base, onToggle }: PermissionMatrixProps) {
  const [search, setSearch] = useState('');
  const actions = matrix.actions ?? [];
  const term = search.trim().toLowerCase();
  const areas = (matrix.areas ?? []).filter((a) => (a.label ?? '').toLowerCase().includes(term));
  return (
    <div className="space-y-2">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <SearchInput value={search} onChange={setSearch} placeholder="Pesquisar área…" className="w-full sm:w-72" />
        {base && <DifferenceLegend />}
      </div>
      <div className="max-h-[55vh] overflow-auto rounded-card border border-hairline">
        {/* Seven actions do not fit a phone: the grid scrolls sideways with the area column fixed (web UI spec §5). */}
        <table data-wide-grid className="min-w-full text-sm">
          <thead className="text-[11px] uppercase tracking-wide text-muted">
            <tr>
              <th scope="col" className="sticky left-0 top-0 z-[3] bg-thead px-3 py-2 text-left">Área</th>
              {actions.map((action) => <th key={action.key} scope="col" className="sticky top-0 z-[2] bg-thead px-3 py-2 text-center">{action.label}</th>)}
            </tr>
          </thead>
          <tbody className="divide-y divide-hairline">
            {areas.map((area) => (
              <tr key={area.key}>
                <th scope="row" className="sticky left-0 z-[1] bg-surface px-3 py-2 text-left font-medium text-fg">{area.label}</th>
                {base && area.administratorOnly
                  ? <td colSpan={actions.length} className="px-3 py-2 text-xs text-muted">Só o Administrador. Um perfil da empresa não abre esta área.</td>
                  : actions.map((action) => <PermissionCell key={action.key} area={area} action={action} granted={granted} base={base} onToggle={onToggle} />)}
              </tr>
            ))}
          </tbody>
        </table>
        {areas.length === 0 && <EmptyState title="Nenhuma área com esse nome." />}
      </div>
    </div>
  );
}

function PermissionCell({ area, action, granted, base, onToggle }: Omit<PermissionMatrixProps, 'matrix'> & { area: PermissionAreaDTO; action: PermissionActionDTO }) {
  if (!action.key || !area.actions?.includes(action.key)) return <td className="px-3 py-2" />;
  const key = permissionKey(area.key, action.key);
  const on = granted.has(key);
  const changed = !!base && differsFromBase(key, granted, base);
  const difference = on ? 'ligada, ao contrário do perfil de base' : 'desligada, ao contrário do perfil de base';
  return (
    <td className={cn('px-3 py-2 text-center', changed && 'bg-amber-500/15')} title={changed ? `Permissão ${difference}` : undefined}>
      <span className="inline-flex items-center gap-1">
        <Input type="checkbox" checked={on} disabled={!onToggle} onChange={() => onToggle?.(key)}
          aria-label={`${area.label}: ${action.label}${changed ? ` (${difference})` : ''}`} />
        {changed && <span aria-hidden className="w-2 text-xs font-bold text-amber-700 dark:text-amber-300">{on ? '+' : '−'}</span>}
      </span>
    </td>
  );
}

/** The sign says the same as the colour, for whoever does not tell the colours apart. */
function DifferenceLegend() {
  return (
    <p className="flex flex-wrap items-center gap-x-3 gap-y-1 text-xs text-muted">
      <span className="rounded bg-amber-500/15 px-1.5 py-0.5"><b className="text-amber-700 dark:text-amber-300">+</b> ligada a mais do que no perfil de base</span>
      <span className="rounded bg-amber-500/15 px-1.5 py-0.5"><b className="text-amber-700 dark:text-amber-300">−</b> desligada em relação ao perfil de base</span>
    </p>
  );
}
