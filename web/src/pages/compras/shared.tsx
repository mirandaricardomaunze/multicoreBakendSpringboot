/** Dados e campos partilhados pelos separadores de Compras (PurchaseMetadataCoordinator, DocumentCurrencyField, SupplierInvoiceFields). */
import { useEffect, useState } from 'react';
import { Input, Select } from '@/components/ui';
import { useApi } from '@/hooks/api';
import { purchasesApi } from '@/api/modules/purchases';
import { purchasesSupportApi } from '@/api/modules/purchasesSupport';
import { CurrencyCodeValues } from '@/contracts/generated';
import { today } from '@/lib/format';
import { useCompanyId } from '@/components/domain/inventory';

export function useSuppliers() {
  const companyId = useCompanyId();
  return useApi(['purchases', 'suppliers'], () => purchasesApi.getSuppliersByCompany(companyId), { enabled: companyId > 0 });
}
export function useTreasuryAccounts() {
  return useApi(['purchases', 'treasury-accounts'], purchasesSupportApi.getAllAccounts, { staleTime: 30_000 });
}
export function useBaseCurrency(): string {
  const q = useApi(['purchases', 'base-currency'], purchasesSupportApi.baseCurrency, { staleTime: 300_000 });
  return q.data?.currency || 'MZN';
}

export interface CurrencyValue { currency: string; rate: string }

/** DocumentCurrencyField: moeda do documento e câmbio (proposto pela tabela de câmbios para a moeda estrangeira). */
export function CurrencyField({ value, onChange, base, disabled }: { value: CurrencyValue; onChange: (v: CurrencyValue) => void; base: string; disabled?: boolean }) {
  const foreign = value.currency !== base;
  const propose = async (currency: string) => {
    if (currency === base) { onChange({ currency, rate: '' }); return; }
    onChange({ currency, rate: '' });
    try {
      const p = await purchasesSupportApi.proposeExchangeRate(currency, today());
      if (p?.rate != null) onChange({ currency, rate: String(p.rate) });
    } catch { /* sem proposta: o backend pede o câmbio */ }
  };
  return (
    <div className="form-flow">
      <Select label="Moeda" value={value.currency} disabled={disabled} onChange={(e) => propose(e.target.value)}
        options={CurrencyCodeValues.map((c) => ({ value: c, label: c }))} />
      <Input label={`Câmbio (1 ${value.currency} em ${base})`} inputMode="decimal" disabled={disabled || !foreign}
        value={foreign ? value.rate : '1'} placeholder="Proposto pelo servidor" onChange={(e) => onChange({ ...value, rate: e.target.value })} />
    </div>
  );
}

export interface InvoiceValue { number: string; date: string; dueDate: string }
export const EMPTY_INVOICE: InvoiceValue = { number: '', date: '', dueDate: '' };

/** SupplierInvoiceFields: nº, data e vencimento da fatura do fornecedor. */
export function SupplierInvoiceInputs({ value, onChange }: { value: InvoiceValue; onChange: (v: InvoiceValue) => void }) {
  return (
    <div className="form-flow">
      <Input label="Fatura do fornecedor (nº)" value={value.number} onChange={(e) => onChange({ ...value, number: e.target.value })} />
      <Input label="Data da fatura" type="date" value={value.date} onChange={(e) => onChange({ ...value, date: e.target.value })} />
      <Input label="Vencimento" type="date" value={value.dueDate} onChange={(e) => onChange({ ...value, dueDate: e.target.value })} />
    </div>
  );
}

export function useDefaultCurrency(base: string): [CurrencyValue, (v: CurrencyValue) => void] {
  const [v, setV] = useState<CurrencyValue>({ currency: base, rate: '' });
  useEffect(() => { setV((cur) => (cur.currency === 'MZN' && !cur.rate ? { currency: base, rate: '' } : cur)); }, [base]);
  return [v, setV];
}

/** Taxa de IVA em percentagem (16) → fracção (0.16), como ComprasPanel.parsePercentageOrNull. */
export function percentToRate(raw: string): number | null | 'invalid' {
  if (!raw.trim()) return null;
  const n = Number(raw.trim().replace(',', '.'));
  if (!Number.isFinite(n) || n < 0 || n > 100) return 'invalid';
  return Math.round((n / 100) * 10000) / 10000;
}
export function rateLabel(rate: number | null | undefined): string {
  if (rate == null) return '—';
  return `${Number((rate * 100).toFixed(2))}%`;
}
export const dash = (v: string | null | undefined) => (v && v.trim() ? v : '—');
