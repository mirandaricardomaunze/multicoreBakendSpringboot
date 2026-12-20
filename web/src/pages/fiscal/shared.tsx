import { Input, Select } from '@/components/ui';

export const MONTHS = ['Janeiro', 'Fevereiro', 'Março', 'Abril', 'Maio', 'Junho', 'Julho', 'Agosto', 'Setembro', 'Outubro', 'Novembro', 'Dezembro'];
export const pad2 = (n: number) => String(n).padStart(2, '0');
export const lastDay = (y: number, m: number) => new Date(y, m, 0).getDate();

export { useCompanyId } from '@/hooks/useAccess';

export function PeriodPicker({ year, month, onChange }: { year: number; month: number; onChange: (y: number, m: number) => void }) {
  return (
    <div className="flex items-end gap-2">
      <Select label="Mês" value={month} onChange={(e) => onChange(year, Number(e.target.value))} containerClassName="w-36"
        options={MONTHS.map((m, i) => ({ value: i + 1, label: m }))} />
      <Input label="Ano" type="number" min={2000} max={2100} value={year} onChange={(e) => onChange(Number(e.target.value), month)} containerClassName="w-24" />
    </div>
  );
}

export function parseNumber(text: string): number | null {
  const t = text.trim().replace(/\s/g, '');
  if (!t) return null;
  let c = t;
  if (c.includes(',') && c.includes('.')) c = c.lastIndexOf(',') > c.lastIndexOf('.') ? c.replace(/\./g, '').replace(',', '.') : c.replace(/,/g, '');
  else if (c.includes(',')) c = c.replace(',', '.');
  const n = Number(c);
  return Number.isFinite(n) ? n : null;
}

export const pctLabel = (fraction?: number | null) => (fraction == null ? '—' : `${Number((fraction * 100).toFixed(4)).toString().replace('.', ',')} %`);
