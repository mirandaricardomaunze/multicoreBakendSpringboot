/** Selector com pesquisa — equivalente ao ProductSearchComboBox / SearchableComboBox do desktop. */
import { useMemo, useState } from 'react';
import { Button, Input } from '@/components/ui';
import { cn } from '@/lib/cn';

export interface PickerItem { id: number; label: string; search: string }

export function SearchPicker({ label, items, value, onChange, placeholder, disabled, required, error }: {
  label: string; items: PickerItem[]; value: number | null; onChange: (id: number | null) => void;
  placeholder?: string; disabled?: boolean; required?: boolean; error?: string;
}) {
  const selected = items.find((i) => i.id === value) ?? null;
  const [text, setText] = useState('');
  const [open, setOpen] = useState(false);
  const matches = useMemo(() => {
    const t = text.trim().toLowerCase();
    return (t ? items.filter((i) => i.search.toLowerCase().includes(t)) : items).slice(0, 50);
  }, [items, text]);

  return (
    <div className="relative">
      <Input label={label} required={required} disabled={disabled} error={error} placeholder={placeholder}
        value={open ? text : selected?.label ?? ''}
        onFocus={() => { setText(''); setOpen(true); }}
        onBlur={() => setTimeout(() => setOpen(false), 150)}
        onChange={(e) => { setText(e.target.value); setOpen(true); }} />
      {open && !disabled && (
        <ul className="absolute z-10 mt-1 max-h-60 w-full overflow-y-auto rounded-lg border border-hairline bg-surface py-1 text-sm shadow-lg">
          {matches.length === 0 && <li className="px-3 py-2 text-muted">Sem resultados</li>}
          {matches.map((i) => (
            <li key={i.id}>
              <Button variant="ghost" size="sm" onMouseDown={(e) => e.preventDefault()}
                onClick={() => { onChange(i.id); setOpen(false); }}
                className={cn('w-full justify-start rounded-none font-normal', i.id === value && 'bg-brand-50 dark:bg-brand-900/30')}>
                {i.label}
              </Button>
            </li>
          ))}
        </ul>
      )}
    </div>
  );
}

/** Opções de produto para o SearchPicker (SKU — nome; pesquisa por SKU, nome, código de barras e referência). */
export function productItems(products: Array<{ id?: number | null; sku?: string | null; name?: string | null; barcode?: string | null; reference?: string | null }> | undefined): PickerItem[] {
  return (products ?? []).filter((p) => p.id != null).map((p) => ({
    id: p.id!, label: `${p.sku ?? ''} — ${p.name ?? ''}`, search: `${p.sku ?? ''} ${p.name ?? ''} ${p.barcode ?? ''} ${p.reference ?? ''}`,
  }));
}

/** Opções de cliente para o SearchPicker. */
export function clientItems(clients: Array<{ id?: number | null; name?: string | null; taxId?: string | null; code?: string | null }> | undefined): PickerItem[] {
  return (clients ?? []).filter((c) => c.id != null).map((c) => ({
    id: c.id!, label: `${c.name ?? ''}${c.taxId ? `  ·  NUIT ${c.taxId}` : ''}`, search: `${c.name ?? ''} ${c.taxId ?? ''} ${c.code ?? ''}`,
  }));
}
