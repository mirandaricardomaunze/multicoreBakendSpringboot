/**
 * Quantity fields of every stock-in screen, as in PHC (docs/CADASTRO_POR_CAIXAS_SPEC.md §6): boxes, packages per box,
 * units per package, the units per box and the total worked out, and loose packages and units for an incomplete box.
 */
import { Input } from '@/components/ui';
import { fmtNumber } from '@/lib/format';
import { packagingError, totalUnits, unitsPerBox, wholeNumber, type PackagingEntry } from '@/lib/packaging';

export function PackagingQuantityFields({ value, onChange, compositionEditable }: {
  value: PackagingEntry; onChange: (next: PackagingEntry) => void; compositionEditable: boolean;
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
        <Input label="Total de unidades" value={fmtNumber(totalUnits(value))} disabled error={error && totalUnits(value) > 0 ? error : undefined} />
      </div>
    </div>
  );
}
