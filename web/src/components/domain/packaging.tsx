/**
 * Quantity fields of every stock-in screen, as in PHC (docs/CADASTRO_POR_CAIXAS_SPEC.md §6): boxes, packages per box,
 * units per package, the units per box and the total worked out, and loose packages and units for an incomplete box.
 */
import { Input } from '@/components/ui';
import { fmtNumber } from '@/lib/format';
import { fromTotal, packagingError, totalUnits, unitsPerBox, wholeNumber, type PackagingEntry } from '@/lib/packaging';

export function PackagingQuantityFields({ value, onChange, compositionEditable, onTotalTyped, totalLabel = 'Total de unidades', totalText }: {
  value: PackagingEntry; onChange: (next: PackagingEntry) => void; compositionEditable: boolean;
  /** When given, the total can be typed in units too and is split into boxes, packages and units. */
  onTotalTyped?: (units: string) => void; totalLabel?: string; totalText?: string;
}) {
  const field = (key: keyof PackagingEntry) => (e: { target: { value: string } }) => onChange({ ...value, [key]: wholeNumber(e.target.value) });
  const shown = (n: number) => (n > 0 ? String(n) : '');
  const error = packagingError(value);
  const locked = compositionEditable ? undefined : 'Só quem pode alterar artigos muda a composição da caixa.';
  return (
    <div className="space-y-1">
      <div className="form-flow">
        <Input label="Caixas" inputMode="numeric" value={shown(value.boxes)} onChange={field('boxes')} />
        <Input label="Embalagens por caixa" inputMode="numeric" value={shown(value.packagesPerBox)} onChange={field('packagesPerBox')} disabled={!compositionEditable} hint={locked} />
        <Input label="Unidades por embalagem" inputMode="numeric" value={shown(value.unitsPerPackage)} onChange={field('unitsPerPackage')} disabled={!compositionEditable} hint={locked} />
        <Input label="Quantidade por caixa" value={fmtNumber(unitsPerBox(value))} disabled hint="Embalagens por caixa × unidades por embalagem" />
      </div>
      <div className="form-flow">
        <Input label="Embalagens soltas" inputMode="numeric" value={shown(value.loosePackages)} onChange={field('loosePackages')} hint="Caixa incompleta (opcional)" />
        <Input label="Unidades soltas" inputMode="numeric" value={shown(value.looseUnits)} onChange={field('looseUnits')} hint="Opcional" />
        {onTotalTyped
          ? <Input label={totalLabel} required inputMode="numeric" value={totalText ?? shown(totalUnits(value))} onChange={(e) => onTotalTyped(e.target.value)} error={error && totalUnits(value) > 0 ? error : undefined} />
          : <Input label={totalLabel} value={fmtNumber(totalUnits(value))} disabled error={error && totalUnits(value) > 0 ? error : undefined} />}
      </div>
    </div>
  );
}

/** "6 emb/cx × 12 un/emb = 72 un/cx", the composition shown next to a product. */
export const compositionText = (c: Pick<PackagingEntry, 'packagesPerBox' | 'unitsPerPackage'>) =>
  `${c.packagesPerBox} emb/cx × ${c.unitsPerPackage} un/emb = ${c.packagesPerBox * c.unitsPerPackage} un/cx`;

/** Compact boxes, packages and units of a table row (receiving check); the value is the total in units. */
export function PackagingCountCell({ composition, value, onChange, label }: {
  composition: Pick<PackagingEntry, 'packagesPerBox' | 'unitsPerPackage'>; value: string; onChange: (units: string) => void; label: string;
}) {
  const entry = fromTotal(Number(value) || 0, composition);
  const set = (key: 'boxes' | 'loosePackages' | 'looseUnits') => (e: { target: { value: string } }) =>
    onChange(String(totalUnits({ ...entry, [key]: wholeNumber(e.target.value) })));
  const shown = (n: number) => String(n);
  return (
    <div className="space-y-0.5">
      <div className="flex gap-1">
        <Input aria-label={`${label}: caixas`} title="Caixas" className="w-14 text-right" inputMode="numeric" value={shown(entry.boxes)} onChange={set('boxes')} />
        <Input aria-label={`${label}: embalagens soltas`} title="Embalagens soltas" className="w-14 text-right" inputMode="numeric" value={shown(entry.loosePackages)} onChange={set('loosePackages')} />
        <Input aria-label={`${label}: unidades soltas`} title="Unidades soltas" className="w-14 text-right" inputMode="numeric" value={shown(entry.looseUnits)} onChange={set('looseUnits')} />
      </div>
      <p className="text-xs text-muted">cx · emb · un = {fmtNumber(totalUnits(entry))} un</p>
    </div>
  );
}
