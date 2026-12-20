/** Separador "Câmbios" — gui/currency/ExchangeRatesPanel + ExchangeRateFormDialog do desktop. */
import { useEffect, useState } from 'react';
import { HiArrowPath, HiOutlineCheck, HiOutlinePencil, HiOutlinePlus } from 'react-icons/hi2';
import toast from 'react-hot-toast';
import { Button, Card, DataTable, Input, Modal, Select, type Column } from '@/components/ui';
import { useAction, useApi } from '@/hooks/api';
import { exchangeRateApi } from '@/api/modules/financeExchangeRates';
import { CurrencyCodeValues, type ExchangeRateDTO } from '@/contracts/generated';
import { fmtDate, today } from '@/lib/format';
import { parseAmount, useIsAdmin } from './shared';

const fmtRate = (v?: number | null) => (v == null ? '—' : v.toLocaleString('pt-PT', { minimumFractionDigits: 4, maximumFractionDigits: 4 }));

export function ExchangeRatesTab() {
  const admin = useIsAdmin();
  const base = useApi(['finance', 'exchange', 'base'], exchangeRateApi.baseCurrency);
  const rates = useApi(['finance', 'exchange', 'rates'], exchangeRateApi.list);
  const [chosen, setChosen] = useState('MZN');
  const [selected, setSelected] = useState<ExchangeRateDTO | null>(null);
  const [form, setForm] = useState<'new' | ExchangeRateDTO | null>(null);
  useEffect(() => { if (base.data?.currency) setChosen(base.data.currency); }, [base.data?.currency]);
  const baseCurrency = base.data?.currency ?? 'MZN';
  const editable = admin && !!base.data?.editable;

  const saveBase = useAction(() => exchangeRateApi.changeBaseCurrency(chosen), {
    success: (d) => `Moeda base da empresa: ${d?.currency ?? chosen}.`, invalidate: [['finance', 'exchange']],
  });

  const columns: Column<ExchangeRateDTO>[] = [
    { key: 'rateDate', header: 'Data', render: (r) => fmtDate(r.rateDate) },
    { key: 'currency', header: 'Moeda' },
    { key: 'rate', header: 'Câmbio', align: 'right', render: (r) => fmtRate(r.rate) },
  ];

  return (
    <>
      <Card title="Moeda base da empresa" className="mb-4">
        <div className="flex flex-wrap items-end gap-2">
          <Select value={chosen} onChange={(e) => setChosen(e.target.value)} disabled={!editable} className="w-40"
            options={CurrencyCodeValues.map((c) => ({ value: c, label: c }))} />
          <Button variant="success" icon={<HiOutlineCheck />} disabled={!editable} loading={saveBase.isPending} onClick={() => saveBase.mutate()}
            title="Stock, custo médio e contabilidade ficam sempre na moeda base">Guardar moeda base</Button>
        </div>
        <p className="mt-2 text-xs text-muted">
          {base.data?.editable
            ? 'Pode ser alterada enquanto a empresa não tiver documentos nem movimentos.'
            : `Só leitura: a empresa já tem documentos ou movimentos registados em ${baseCurrency}.`}
        </p>
      </Card>
      <p className="mb-2 text-xs text-muted">Câmbio = unidades da moeda base por 1 unidade da moeda estrangeira. Corrigir um câmbio não altera documentos já gravados.</p>
      <DataTable columns={columns} rows={rates.data} loading={rates.isLoading} onRowClick={setSelected} selectedKey={selected?.id ?? null}
        toolbar={<>
          <Button size="sm" variant="outline" icon={<HiArrowPath />} onClick={() => { base.refetch(); rates.refetch(); }}>Actualizar</Button>
          <Button size="sm" variant="outline" icon={<HiOutlinePencil />} disabled={!admin}
            onClick={() => (selected ? setForm(selected) : toast('Seleccione o câmbio a corrigir.'))}>Corrigir câmbio</Button>
          <Button size="sm" variant="success" icon={<HiOutlinePlus />} disabled={!admin} onClick={() => setForm('new')}>Novo câmbio</Button>
        </>} />
      {form && <RateDialog existing={form === 'new' ? null : form} baseCurrency={baseCurrency} onClose={() => setForm(null)} />}
    </>
  );
}

function RateDialog({ existing, baseCurrency, onClose }: { existing: ExchangeRateDTO | null; baseCurrency: string; onClose: () => void }) {
  const foreign = CurrencyCodeValues.filter((c) => c !== baseCurrency);
  const [currency, setCurrency] = useState<string>(foreign[0] ?? '');
  const [date, setDate] = useState(today());
  const [rate, setRate] = useState(existing?.rate != null ? String(existing.rate) : '');
  const save = useAction(() => {
    const value = parseAmount(rate);
    if (value == null || value <= 0) return Promise.reject(new Error('Indique um câmbio maior que zero.'));
    return existing ? exchangeRateApi.correct(existing.id!, value) : exchangeRateApi.create(currency, date, value);
  }, { success: 'Câmbio guardado.', invalidate: [['finance', 'exchange']], onSuccess: onClose });
  return (
    <Modal open onClose={onClose} title={existing ? 'Corrigir câmbio' : 'Novo câmbio'} size="sm"
      footer={<><Button variant="outline" onClick={onClose}>Cancelar</Button><Button loading={save.isPending} onClick={() => save.mutate()}>Guardar</Button></>}>
      <div className="space-y-3">
        {existing ? (
          <>
            <Input label="Moeda" readOnly value={existing.currency ?? ''} />
            <Input label="Data" readOnly value={fmtDate(existing.rateDate)} />
          </>
        ) : (
          <>
            <Select label="Moeda" value={currency} onChange={(e) => setCurrency(e.target.value)} options={foreign.map((c) => ({ value: c, label: c }))} />
            <Input label="Data" type="date" value={date} onChange={(e) => setDate(e.target.value)} />
          </>
        )}
        <Input label={`Câmbio (${baseCurrency} por 1 unidade)`} required inputMode="decimal" value={rate} onChange={(e) => setRate(e.target.value)}
          hint={existing ? 'Documentos já gravados mantêm o câmbio que usaram.' : 'Até 4 casas decimais.'} />
      </div>
    </Modal>
  );
}
